package com.apkc.compilacao;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.eclipse.jdt.core.compiler.CategorizedProblem;
import org.eclipse.jdt.internal.compiler.CompilationResult;
import org.eclipse.jdt.internal.compiler.Compiler;
import org.eclipse.jdt.internal.compiler.DefaultErrorHandlingPolicies;
import org.eclipse.jdt.internal.compiler.ICompilerRequestor;
import org.eclipse.jdt.internal.compiler.batch.CompilationUnit;
import org.eclipse.jdt.internal.compiler.env.ICompilationUnit;
import org.eclipse.jdt.internal.compiler.impl.CompilerOptions;
import org.eclipse.jdt.internal.compiler.problem.DefaultProblemFactory;
/*
 * analisa um arquivo .java inteiro com o ECJ, sem gerar classes, e devolve os problemas
 * não conhece o editor: quem usa converte os Achado pro que precisar
 * o ambiente é criado uma vez e reaproveitado; cada análise cria o seu Compiler
 * não é feito pra rodar em paralelo, mas uma análise por vez em qualquer thread é seguro
 */
public class AnalisadorEcj {
	public static class Achado {
		public final int linha;
		public final int colIni;
		public final int colFim; // coluna logo depois do trecho
		public final String mensagem;
		public final boolean erro; // false = aviso

		public Achado(int linha, int colIni, int colFim, String mensagem, boolean erro) {
			this.linha = linha;
			this.colIni = colIni;
			this.colFim = colFim;
			this.mensagem = mensagem;
			this.erro = erro;
		}
	}

	// o ECJ exige que o arquivo tenha o nome do tipo público
	public static final Pattern TIPO_PUBLICO = Pattern.compile("\\bpublic\\s+(?:(?:final|abstract|strictfp)\\s+)*(?:class|interface|enum|@\\s*interface)\\s+([A-Za-z_$][A-Za-z0-9_$]*)");

	public final AmbienteFontes ambiente;
	public final Map<String, String> opcoes = new HashMap<String, String>();

	// versao: "1.7", a mesma do -source
	public AnalisadorEcj(List<File> jars, List<File> fontes, String versao) {
		ambiente = new AmbienteFontes(jars, fontes);
		opcoes.put(CompilerOptions.OPTION_Source, versao);
		opcoes.put(CompilerOptions.OPTION_TargetPlatform, versao);
		opcoes.put(CompilerOptions.OPTION_Compliance, versao);
		opcoes.put(CompilerOptions.OPTION_Process_Annotations, CompilerOptions.DISABLED);
		opcoes.put(CompilerOptions.OPTION_GenerateClassFiles, CompilerOptions.DISABLED);
	}

	public List<Achado> analisar(final String texto) {
		final List<Achado> r = new ArrayList<Achado>();
		final int[] inicios = iniciosDeLinha(texto);
		final ICompilationUnit unidade = new CompilationUnit(texto.toCharArray(), nomeArquivo(texto) + ".java", "UTF-8");
		final ICompilerRequestor requisitor = new ICompilerRequestor() {
			@Override
			public void acceptResult(CompilationResult resultado) {
				// o ECJ também devolve os problemas dos outros arquivos que ele abriu
				if(resultado.getCompilationUnit() != unidade) return;
				final CategorizedProblem[] problemas = resultado.getProblems();
				if(problemas == null) return;
				for(CategorizedProblem p : problemas) {
					if(!p.isError() && !p.isWarning()) continue;
					final Achado a = converter(texto, inicios, p.getSourceStart(), p.getSourceEnd(), p.getMessage(), p.isError());
					if(a != null) r.add(a);
				}
			}
		};
		final Compiler compilador = new Compiler(
			ambiente,
			DefaultErrorHandlingPolicies.proceedWithAllProblems(),
			new CompilerOptions(opcoes),
			requisitor,
			new DefaultProblemFactory(Locale.ENGLISH)
		);
		compilador.compile(new ICompilationUnit[]{unidade});
		return r;
	}

	// posição no texto (inicio e fim inclusivo) -> linha e colunas; trecho que passa da linha é cortado nela
	public Achado converter(String texto, int[] inicios, int ini, int fim, String mensagem, boolean erro) {
		if(ini < 0 || ini > texto.length()) return null;
		final int linha = linhaDe(inicios, ini);
		final int limite = linha + 1 < inicios.length ? inicios[linha + 1] - 1 : texto.length();
		int ate = fim + 1;
		if(ate > limite) ate = limite;
		if(ate <= ini) ate = ini + 1;
		return new Achado(linha, ini - inicios[linha], ate - inicios[linha], mensagem, erro);
	}

	public int[] iniciosDeLinha(String texto) {
		int total = 1;
		for(int i = 0; i < texto.length(); i++) if(texto.charAt(i) == '\n') total++;
		final int[] r = new int[total];
		int k = 1;
		for(int i = 0; i < texto.length(); i++) {
			if(texto.charAt(i) == '\n') r[k++] = i + 1;
		}
		return r;
	}

	public int linhaDe(int[] inicios, int pos) {
		final int i = Arrays.binarySearch(inicios, pos);
		return i >= 0 ? i : -i - 2;
	}

	public String nomeArquivo(String texto) {
		final Matcher m = TIPO_PUBLICO.matcher(texto);
		return m.find() ? m.group(1) : "Arquivo";
	}

	public void fechar() {
		ambiente.fechar();
	}
}
