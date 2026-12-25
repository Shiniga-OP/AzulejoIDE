package com.apkc.compilacao;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.eclipse.jdt.internal.compiler.batch.CompilationUnit;
import org.eclipse.jdt.internal.compiler.env.INameEnvironment;
import org.eclipse.jdt.internal.compiler.env.NameEnvironmentAnswer;

// procura primeiro nos jars e depois nos .java das pastas de código do projeto
public class AmbienteFontes implements INameEnvironment {
	public final AmbienteJars jars;
	public final List<File> pastas;

	public AmbienteFontes(List<File> jars, List<File> pastas) {
		this.jars = new AmbienteJars(jars);
		this.pastas = new ArrayList<File>(pastas);
	}

	@Override
	public NameEnvironmentAnswer findType(char[][] nome) {
		final NameEnvironmentAnswer r = jars.findType(nome);
		if(r != null) return r;
		final StringBuilder caminho = new StringBuilder();
		for(int i = 0; i < nome.length; i++) {
			if(i > 0) caminho.append('/');
			caminho.append(nome[i]);
		}
		return procurarFonte(caminho.toString());
	}

	@Override
	public NameEnvironmentAnswer findType(char[] tipo, char[][] pacote) {
		final NameEnvironmentAnswer r = jars.findType(tipo, pacote);
		if(r != null) return r;
		return procurarFonte(juntar(pacote, tipo));
	}

	@Override
	public boolean isPackage(char[][] pai, char[] nome) {
		if(jars.isPackage(pai, nome)) return true;
		final String caminho = juntar(pai, nome);
		for(File pasta : pastas) {
			final File f = obter(pasta, caminho);
			if(f != null && f.isDirectory()) return true;
		}
		return false;
	}

	@Override
	public void cleanup() {
		jars.cleanup();
	}

	public void fechar() {
		jars.fechar();
	}

	public NameEnvironmentAnswer procurarFonte(String caminho) {
		for(File pasta : pastas) {
			final File f = obter(pasta, caminho + ".java");
			if(f != null && f.isFile()) {
				return new NameEnvironmentAnswer(new CompilationUnit(null, f.getAbsolutePath(), "UTF-8"), null);
			}
		}
		return null;
	}

	public String juntar(char[][] pacote, char[] nome) {
		final StringBuilder sb = new StringBuilder();
		if(pacote != null) {
			for(char[] parte : pacote) sb.append(parte).append('/');
		}
		return sb.append(nome).toString();
	}

	// compara maiúsculas e minúsculas: o armazenamento do Android não diferencia, o Java sim
	public File obter(File pasta, String caminho) {
		File atual = pasta;
		for(String parte : caminho.split("/")) {
			final String[] nomes = atual.list();
			if(nomes == null || !Arrays.asList(nomes).contains(parte)) return null;
			atual = new File(atual, parte);
		}
		return atual;
	}
}
