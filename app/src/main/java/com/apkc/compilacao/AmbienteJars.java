package com.apkc.compilacao;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.eclipse.jdt.internal.compiler.classfmt.ClassFileReader;
import org.eclipse.jdt.internal.compiler.classfmt.ClassFormatException;
import org.eclipse.jdt.internal.compiler.env.INameEnvironment;
import org.eclipse.jdt.internal.compiler.env.NameEnvironmentAnswer;
/*
 * diz pro ECJ onde estão as classes (android.jar e bibliotecas) sem depender do editor
 * o construtor só lista os nomes; cada .class só é lido quando o ECJ pede, e fica em cache
 * o cache sobrevive entre análises: o ECJ não altera o ClassFileReader depois de pronto
 */
public class AmbienteJars implements INameEnvironment {
	public final Map<String, ZipFile> origem = new HashMap<String, ZipFile>(); // interno -> jar
	public final Set<String> pacotes = new HashSet<String>();
	public final ConcurrentMap<String, ClassFileReader> cache = new ConcurrentHashMap<String, ClassFileReader>();
	public final Set<String> falhas = Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

	public AmbienteJars(List<File> jars) {
		for(File jar : jars) {
			if(jar == null || !jar.isFile()) continue;
			try {
				indexar(new ZipFile(jar));
			} catch(IOException e) {
				System.out.println("[ERRO]: ao abrir " + jar.getName() + ": " + e.getMessage());
			}
		}
	}

	public void indexar(ZipFile zip) {
		final Enumeration<? extends ZipEntry> en = zip.entries();
		while(en.hasMoreElements()) {
			final String nome = en.nextElement().getName();
			if(!nome.endsWith(".class")) continue;
			final String interno = nome.substring(0, nome.length() - 6);
			if(origem.containsKey(interno)) continue;
			origem.put(interno, zip);
			registrarPacotes(interno);
		}
	}

	// "a/b/C" registra "a" e "a/b"
	public void registrarPacotes(String interno) {
		int i = interno.indexOf('/');
		while(i >= 0) {
			pacotes.add(interno.substring(0, i));
			i = interno.indexOf('/', i + 1);
		}
	}

	public String juntar(char[][] partes) {
		final StringBuilder sb = new StringBuilder();
		for(int i = 0; i < partes.length; i++) {
			if(i > 0) sb.append('/');
			sb.append(partes[i]);
		}
		return sb.toString();
	}

	@Override
	public NameEnvironmentAnswer findType(char[][] nomeComposto) {
		return achar(juntar(nomeComposto));
	}

	@Override
	public NameEnvironmentAnswer findType(char[] tipo, char[][] pacote) {
		if(pacote == null || pacote.length == 0) return achar(new String(tipo));
		return achar(juntar(pacote) + "/" + new String(tipo));
	}

	@Override
	public boolean isPackage(char[][] pai, char[] nome) {
		if(pai == null || pai.length == 0) return pacotes.contains(new String(nome));
		return pacotes.contains(juntar(pai) + "/" + new String(nome));
	}

	// o compilador chama no fim de cada análise: não fecha nada aqui, os jars são reaproveitados
	@Override
	public void cleanup() {
	}

	public NameEnvironmentAnswer achar(String interno) {
		ClassFileReader leitor = cache.get(interno);
		if(leitor == null) {
			if(falhas.contains(interno)) return null;
			leitor = ler(interno);
			if(leitor == null) {
				falhas.add(interno);
				return null;
			}
			final ClassFileReader anterior = cache.putIfAbsent(interno, leitor);
			if(anterior != null) leitor = anterior;
		}
		return new NameEnvironmentAnswer(leitor, null);
	}

	public ClassFileReader ler(String interno) {
		final ZipFile zip = origem.get(interno);
		if(zip == null) return null;
		InputStream entrada = null;
		try {
			final ZipEntry e = zip.getEntry(interno + ".class");
			if(e == null) return null;
			entrada = zip.getInputStream(e);
			final ByteArrayOutputStream saida = new ByteArrayOutputStream();
			final byte[] buf = new byte[8192];
			int n;
			while((n = entrada.read(buf)) != -1) saida.write(buf, 0, n);
			return new ClassFileReader(saida.toByteArray(), (interno + ".class").toCharArray(), true);
		} catch(IOException e) {
			System.out.println("[ERRO]: ao ler " + interno + ": " + e.getMessage());
		} catch(ClassFormatException e) {
			System.out.println("[ERRO]: classe inválida " + interno + ": " + e);
		} finally {
			if(entrada != null) {
				try {
					entrada.close();
				} catch(IOException e) {
					// ignora
				}
			}
		}
		return null;
	}

	// só quando não for mais usar o ambiente
	public void fechar() {
		final Set<ZipFile> zips = new HashSet<ZipFile>(origem.values());
		for(ZipFile z : zips) {
			try {
				z.close();
			} catch(IOException e) {
				// ignora
			}
		}
	}
}
