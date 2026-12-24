package com.azulejo;

import com.apkc.compilacao.Aapt2;
import com.apkc.compilacao.AnalisadorEcj;
import com.apkc.compilacao.Processo;
import com.apkc.projeto.Projeto;
import com.apkc.projeto.Chave;
import com.apkc.projeto.Biblis;
import com.azulejo.util.ArquivosUtil;
import com.auto.ArquivoAuto;
import com.auto.No;
import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.widget.ScrollView;
import com.android.graficos.Canvas;
import com.android.EditorAndroidCanvas;
import com.azulejo.debug.Logs;
import com.azulejo.tema.Botao;
import com.azulejo.tema.TelaTemas;
import com.azulejo.tema.Tema;
import com.azulejo.tema.Relevo;
import android.graphics.Typeface;
import android.view.Gravity;
import com.azulejo.gerenciador.GerenciadorArquivos;
import com.uniditor.editores.VisaoEditor;
import com.uniditor.sintaxe.TokenizadorJava;
import com.uniditor.sintaxe.TokenizadorXml;
import com.uniditor.sintaxe.TokenizadorAuto;
import com.uniditor.Util;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import com.uniditor.completar.CompletadorPalavras;
import com.uniditor.completar.CompletadorJars;
import com.uniditor.completar.IndiceJars;

public class InicioActivity extends Activity {
	public Logs logs;
	public static String raiz;
	public VisaoEditor visaoEditor;
	public DetectorEcj detectorEcj;
	public CompletadorJars completadorJars;
	public TokenizadorJava tokJava;
	public final TokenizadorXml tokXml = new TokenizadorXml();
	public final TokenizadorAuto tokAuto = new TokenizadorAuto();
	public GerenciadorArquivos gerenciador;
	public FrameLayout tela;
	public View editor;
	public File arquivoAberto;
	public String androidJar;
	public String lambdasJar;
	public static File moduloAtual; // pasta com o modulo.auto aberto no momento(null = nenhum ainda)
	public Botao abrirProjeto;
	public Botao criarProjeto;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
		Tema.carregar(this);

		// getExternalMediaDirs() pode vir vazio ou com null em alguns aparelhos
		File[] midias = getExternalMediaDirs();
		if(midias != null && midias.length > 0 && midias[0] != null) {
			raiz = midias[0].getAbsolutePath();
		} else {
			raiz = getFilesDir().getAbsolutePath();
		}
		androidJar = raiz + "/android.jar";
		lambdasJar = null; // raiz + "/core-lambda-stubs.jar";

		tokJava = new TokenizadorJava();

		visaoEditor = new VisaoEditor(
			new Canvas(
				0xFFFFFFFF, // cor das formas
				0xFF1E1E1E // cor do fundo
			), // renderizador
			tokJava // regras de sintaxe
		);
		completadorJars = new CompletadorJars(new CompletadorPalavras(tokJava.PALAVRAS_CHAVE, tokJava.TIPOS));
		visaoEditor.completador = completadorJars;
		detectorEcj = new DetectorEcj();
		visaoEditor.detector = detectorEcj;
		final Runnable carregarJars = new Runnable() {
			@Override
			public void run() {
				final List<File> jars = new ArrayList<File>();
				jars.add(new File(androidJar));
				completadorJars.indice = new IndiceJars(jars);
				detectorEcj.analisador = new AnalisadorEcj(moduloAtual == null ? jars : jarsDoModulo(), "1.7");
			}
		};
		new Thread(carregarJars).start();
		editor = new EditorAndroidCanvas(this, visaoEditor);

		visaoEditor.render.defFonte(
			Util.arquivo.copiarAssets("firacode-regular.ttf")
		);
		gerenciador = new GerenciadorArquivos(this);
		gerenciador.defRaiz(new File(raiz));
		ArquivosUtil.carregarPreferencias();
		if(gerenciador.atual != null) gerenciador.abrirPasta(gerenciador.atual);

		abrirProjeto = new Botao(this, "Abrir projeto");
		abrirProjeto.setVisibility(View.GONE);
		abrirProjeto.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					moduloAtual = gerenciador.atual;
					abrirProjeto.setVisibility(View.GONE);
					Toast.makeText(InicioActivity.this, "Projeto aberto: " + moduloAtual.getName(), Toast.LENGTH_SHORT).show();

					// o analisador passa a enxergar também os jars do módulo
					final List<File> jarsModulo = jarsDoModulo();
					new Thread(new Runnable() {
							@Override
							public void run() {
								detectorEcj.analisador = new AnalisadorEcj(jarsModulo, "1.7");
							}
						}).start();
				}
			});
		gerenciador.addView(abrirProjeto, new LinearLayout.LayoutParams(-1, -2));

		final CriadorProjeto criador = new CriadorProjeto(this, new CriadorProjeto.Ouvinte() {
				@Override
				public void aoCriar(File projeto) {
					gerenciador.abrirPasta(projeto);
					Toast.makeText(InicioActivity.this, "Projeto criado: " + projeto.getName(), Toast.LENGTH_SHORT).show();
				}
			});
		criarProjeto = new Botao(this, "Criar projeto");
		criarProjeto.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					criador.abrir(gerenciador.atual != null ? gerenciador.atual : new File(raiz));
				}
			});
		gerenciador.addView(criarProjeto, new LinearLayout.LayoutParams(-1, -2));

		gerenciador.defOuvinte(new GerenciadorArquivos.Ouvinte() {
				@Override
				public void aoAbrir(File arquivo) {
					abrir(arquivo);
				}

				@Override
				public void aoExcluir(File arquivo) {
					fechouExcluido(arquivo);
				}

				@Override
				public void aoNavegar(File pasta) {
					// moduloAtual é null até o usuário abrir um projeto
					if(
						pasta != null &&
						ArquivoAuto.temModulo(pasta) &&
						(moduloAtual == null || !moduloAtual.getAbsolutePath().equals(pasta.getAbsolutePath()))
						) abrirProjeto.setVisibility(View.VISIBLE);
					else abrirProjeto.setVisibility(View.GONE);
				}
			});
		final Botao compilar = new Botao(this, "Compilar");
		compilar.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					logs.texto.setText("");
					compilarModulo();
				}
			});
		final EditText texto = new EditText(this);
		texto.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);

		// só leitura, mas ainda dá pra selecionar e copiar
		texto.setKeyListener(null);
		texto.setTextIsSelectable(true);
		texto.setTypeface(Typeface.MONOSPACE);
		texto.setTextSize(12);
		texto.setGravity(Gravity.TOP);
		texto.setBackground(null);

		final ScrollView div = new ScrollView(this);
		div.setFillViewport(true);
		div.addView(texto, new ScrollView.LayoutParams(-1, -2));

		LinearLayout painelLogs = new LinearLayout(this);
		painelLogs.setOrientation(LinearLayout.VERTICAL);
		painelLogs.addView(compilar, new LinearLayout.LayoutParams(-1, -2));
		painelLogs.addView(div, new LinearLayout.LayoutParams(-1, 0, 1f));

		// uma coisa por vez: gerenciador, editor ou logs (celular vertical não comporta três painéis)
		tela = new FrameLayout(this);
		tela.addView(gerenciador);
		tela.addView(editor);
		tela.addView(painelLogs);
		final LinearLayout barra = new LinearLayout(this);
		final LinearLayout raizTela = new LinearLayout(this);
		final Runnable aplicarTema = new Runnable() {
			@Override
			public void run() {
				div.setBackground(new Relevo(getResources().getDisplayMetrics().density));
				compilar.requestLayout();
				compilar.invalidate();
				abrirProjeto.requestLayout();
				abrirProjeto.invalidate();
				criarProjeto.requestLayout();
				criarProjeto.invalidate();
				final int lugar = Tema.embaixo ? 1 : 0;
				if(raizTela.indexOfChild(barra) >= 0 && raizTela.indexOfChild(barra) != lugar) {
					raizTela.removeView(barra);
					raizTela.addView(barra, lugar);
				}
				texto.setTextColor(Tema.cores[Tema.TEXTO]);
				gerenciador.aplicarTema();
				tela.setBackgroundColor(Tema.cores[Tema.FUNDO]);
				for(int i = 0; i < barra.getChildCount(); i++) {
					barra.getChildAt(i).requestLayout();
					barra.getChildAt(i).invalidate();
				}
			}
		};
		final TelaTemas temas = new TelaTemas(this, new File(raiz, "temas"), aplicarTema);
		tela.addView(temas);
		mostrar(gerenciador);

		barra.setOrientation(LinearLayout.HORIZONTAL);
		barra.addView(aba("Arquivos", gerenciador), new LinearLayout.LayoutParams(0, -2, 1f));
		barra.addView(aba("Editor", editor), new LinearLayout.LayoutParams(0, -2, 1f));
		barra.addView(aba("Logs", painelLogs), new LinearLayout.LayoutParams(0, -2, 1f));

		barra.addView(aba("Temas", temas), new LinearLayout.LayoutParams(0, -2, 1f));

		Botao salvar = new Botao(this, "Salvar");
		salvar.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					salvar();
				}
			});
		barra.addView(salvar, new LinearLayout.LayoutParams(0, -2, 1f));

		raizTela.setOrientation(LinearLayout.VERTICAL);
		raizTela.addView(barra, new LinearLayout.LayoutParams(-1, -2));
		raizTela.addView(tela, new LinearLayout.LayoutParams(-1, 0, 1f));
		raizTela.setFitsSystemWindows(true);
		setContentView(raizTela);
		aplicarTema.run();

		logs = new Logs(this);
		// o Logs procurava R.id.logs e R.id.div, agora as views vêm daqui
		Logs.texto = texto;
		Logs.div = div;

		System.setOut(logs);
		System.setErr(logs);

		new Atualizador(this).verificar(carregarJars);
    }

	public Botao aba(String titulo, final View alvo) {
		Botao botao = new Botao(this, titulo);
		botao.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					mostrar(alvo);
					if(alvo == gerenciador) gerenciador.atualizar();
				}
			});
		return botao;
	}

	// android.jar + os jars que o modulo.auto do módulo aberto declara em biblis
	public List<File> jarsDoModulo() {
		final List<File> r = new ArrayList<File>();
		r.add(new File(androidJar));
		final No biblis = ArquivoAuto.carregarModulo(moduloAtual).pos("biblis");
		if(biblis != null) {
			for(String padrao : textos(biblis.pos("jars"))) r.addAll(Biblis.jars(moduloAtual.getAbsolutePath() + "/" + padrao));
		}
		return r;
	}

	// compila so o modulo aberto pelo botao "Abrir projeto" (le direto o modulo.auto dele, sem projeto.auto)
	public void compilarModulo() {
		if(moduloAtual == null) {
			Toast.makeText(this, "Nenhum projeto aberto: navegue até uma pasta com modulo.auto", Toast.LENGTH_SHORT).show();
			return;
		}
		No config = ArquivoAuto.carregarModulo(moduloAtual);
		No android = config.pos("android");

		final String modulo = moduloAtual.getAbsolutePath() + "/";
		final List<String> fontes = new ArrayList<String>();
		for(String f : textos(config.pos("java"))) fontes.add(modulo + f);
		final String res = modulo + android.posTexto("res");
		final String manifest = modulo + android.posTexto("androidManifest");

		No assinar = android.pos("assinar");

		// pega uma chave que ja existe ou cria uma se não existir
		Chave chave = new Chave(
			modulo + assinar.posTexto("chave"),
			assinar.posTexto("nome"),
			assinar.posTexto("dono"),
			assinar.posTexto("senha")
		);

		Projeto projeto = new Projeto(modulo, fontes, res, manifest, chave);
		projeto.versaoJava = config.posTexto("versaoJava");
		projeto.versaoAlvo = config.posTexto("versaoAlvo");
		final String assets = android.posTexto("assets");
		if(assets != null) projeto.assets = modulo + assets;
		projeto.sdkMinimo = android.posTexto("sdkMinimo");
		projeto.sdkAlvo = android.posTexto("sdkAlvo");
		projeto.codigoVersao = android.posTexto("codigoVersao");
		projeto.nomeVersao = android.posTexto("nomeVersao");

		No biblis = config.pos("biblis");
		if(biblis != null) {
			for(String padrao : textos(biblis.pos("jars"))) projeto.jars.addAll(Biblis.jars(modulo + padrao));
			final String jni = biblis.posTexto("jni");
			if(jni != null) projeto.nativas = Biblis.nativas(modulo + jni);
		}
		Aapt2 aapt2 = new Aapt2(getApplicationInfo().nativeLibraryDir + "/libaapt2.so");
		Processo processo = new Processo(projeto);
		final File apk = new File(modulo + "app.apk");
		processo.aoTerminar = new Runnable() {
			@Override
			public void run() {
				instalar(apk);
			}
		};
		processo.compilarAPK(androidJar, lambdasJar, aapt2);
	}

	// abre o instalador do sistema com o APK
	public void instalar(File apk) {
		try {
			ProvedorApk.apk = apk;
			// antes do Android 7 o instalador só aceita file://
			final Uri uri = Build.VERSION.SDK_INT >= 24 ? ProvedorApk.URI : Uri.fromFile(apk);
			final Intent i = new Intent(Intent.ACTION_VIEW);
			i.setDataAndType(uri, "application/vnd.android.package-archive");
			i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
			startActivity(i);
		} catch(Exception e) {
			System.out.println("ERRO ao instalar: " + e + "\n");
		}
	}

	// aceita um texto ou uma lista de textos
	public List<String> textos(No no) {
		final List<String> r = new ArrayList<String>();
		if(no == null) return r;
		if(no.ehLista()) {
			for(No item : no.lista) r.add(item.texto);
		} else if(no.texto != null) {
			r.add(no.texto);
		}
		return r;
	}

	// deixa so uma das tres views visiveis
	public void mostrar(View alvo) {
		for(int i = 0; i < tela.getChildCount(); i++) {
			final View filho = tela.getChildAt(i);
			filho.setVisibility(filho == alvo ? View.VISIBLE : View.GONE);
		}
	}

	@Override
	public void onBackPressed() {
		if(gerenciador.getVisibility() == View.VISIBLE) {
			if(!gerenciador.subir()) super.onBackPressed();
		} else {
			mostrar(gerenciador);
		}
	}

	public void abrir(File arquivo) {
		final String texto = ArquivosUtil.ler(arquivo);

		if(texto == null) return;

		arquivoAberto = arquivo;
		visaoEditor.entrada.limparSelecao();
		aplicarSintaxe(arquivo);
		visaoEditor.defTexto(texto);
		mostrar(editor);
	}

	// liga os recursos do editor conforme o sufixo do arquivo
	public void aplicarSintaxe(File arquivo) {
		final String nome = arquivo.getName();
		final boolean java = nome.endsWith(".java");
		visaoEditor.completador = java ? completadorJars : null;
		visaoEditor.detector = java ? detectorEcj : null;
		if(java) visaoEditor.tokenizador = tokJava;
		else if(nome.endsWith(".xml")) visaoEditor.tokenizador = tokXml;
		else if(nome.endsWith(".auto")) visaoEditor.tokenizador = tokAuto;
		else visaoEditor.tokenizador = null;
	}

	// se o arquivo aberto foi excluido(ou está dentro da pasta excluida), solta ele pra o Salvar não recriar
	public void fechouExcluido(File excluido) {
		if(arquivoAberto == null) return;

		final String aberto = arquivoAberto.getAbsolutePath();
		final String alvo = excluido.getAbsolutePath();

		if(aberto.equals(alvo) || aberto.startsWith(alvo + "/")) {
			arquivoAberto = null;
			visaoEditor.entrada.limparSelecao();
			visaoEditor.defTexto("");
		}
	}

	// monta o texto linha a linha(so uso os metodos do buffer que ja vi sendo usados)
	public String textoEditor() {
		final StringBuilder sb = new StringBuilder();
		final int total = visaoEditor.buffer.totalLinhas();

		for(int i = 0; i < total; i++) {
			if(i > 0) sb.append("\n");
			sb.append(visaoEditor.buffer.linha(i));
		}
		return sb.toString();
	}

	public void salvar() {
		if(arquivoAberto == null) {
			Toast.makeText(this, "Nenhum arquivo aberto", Toast.LENGTH_SHORT).show();
			return;
		}
		final boolean ok = ArquivosUtil.salvar(arquivoAberto, textoEditor());
		Toast.makeText(this, ok ? "Salvo: " + arquivoAberto.getName() : "Falha ao salvar", Toast.LENGTH_SHORT).show();
	}

	@Override
	protected void onPause() {
		super.onPause(); // obrigatório: sem isso o Android lança SuperNotCalledException
		ArquivosUtil.salvarPreferencias();
	}
}
