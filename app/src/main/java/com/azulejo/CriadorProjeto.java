package com.azulejo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.res.AssetManager;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import com.azulejo.util.ArquivosUtil;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CriadorProjeto {
	public static final String OPCOES = "exemplos/projetos.json";

	public interface Ouvinte {
		void aoCriar(File projeto);
	}

	public final Activity tela;
	public final Ouvinte ouvinte;

	public CriadorProjeto(Activity tela, Ouvinte ouvinte) {
		this.tela = tela;
		this.ouvinte = ouvinte;
	}

	// mostra os tipos de projeto do JSON
	public void abrir(final File pasta) {
		try {
			final String json = new String(lerBytes(tela.getAssets().open(OPCOES)), "UTF-8");
			final JSONArray projetos = new JSONObject(json).getJSONArray("projetos");
			final String[] nomes = new String[projetos.length()];
			final String[] caminhos = new String[projetos.length()];
			for(int i = 0; i < projetos.length(); i++) {
				final JSONObject p = projetos.getJSONObject(i);
				nomes[i] = p.getString("nome");
				caminhos[i] = p.getString("caminho");
			}
			new AlertDialog.Builder(tela)
				.setTitle("Criar projeto")
				.setItems(nomes, new DialogInterface.OnClickListener() {
					@Override
					public void onClick(DialogInterface d, int i) {
						pedirDados(pasta, nomes[i], caminhos[i]);
					}
				})
				.show();
		} catch(IOException e) {
			avisar("Erro ao ler " + OPCOES + ": " + e.getMessage());
		} catch(JSONException e) {
			avisar("JSON inválido: " + e.getMessage());
		}
	}

	public void pedirDados(final File pasta, String titulo, final String caminho) {
		final EditText nome = new EditText(tela);
		nome.setHint("Nome do projeto");
		nome.setSingleLine(true);
		final EditText pacote = new EditText(tela);
		pacote.setHint("Pacote (ex: com.exemplo.app)");
		pacote.setSingleLine(true);

		final LinearLayout campos = new LinearLayout(tela);
		campos.setOrientation(LinearLayout.VERTICAL);
		campos.addView(nome, new LinearLayout.LayoutParams(-1, -2));
		campos.addView(pacote, new LinearLayout.LayoutParams(-1, -2));

		final AlertDialog dialogo = new AlertDialog.Builder(tela)
			.setTitle(titulo)
			.setView(campos)
			.setPositiveButton("Criar", null)
			.setNegativeButton("Cancelar", null)
			.show();

		// definido depois do show() pra o diálogo não fechar quando os dados estiverem errados
		dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					final String n = nome.getText().toString().trim();
					final String p = pacote.getText().toString().trim();

					if(!n.matches("[\\p{L}\\p{N}_ -]+")) {
						nome.setError("Use letras, números, espaço, _ ou -");
						return;
					}
					if(!p.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+")) {
						pacote.setError("Pacote inválido");
						return;
					}
					final File destino = new File(pasta, n);
					if(destino.exists()) {
						nome.setError("Já existe uma pasta com esse nome");
						return;
					}
					dialogo.dismiss();
					criar(caminho, destino, n, p);
				}
			});
	}

	public void criar(String caminho, File destino, String nome, String pacote) {
		if(caminho.endsWith("/")) caminho = caminho.substring(0, caminho.length() - 1);

		try {
			final AssetManager assets = tela.getAssets();
			final String[] filhos = assets.list(caminho);
			if(filhos == null || filhos.length == 0) throw new IOException("modelo não encontrado: " + caminho);
			if(!destino.mkdirs()) throw new IOException("não foi possível criar a pasta");

			for(String filho : filhos) copiar(assets, caminho + "/" + filho, destino, filho, nome, pacote);
			ouvinte.aoCriar(destino);
		} catch(IOException e) {
			// o destino não existia antes, então pode apagar o que ficou pela metade
			if(destino.exists()) ArquivosUtil.excluir(destino);
			avisar("Erro ao criar projeto: " + e.getMessage());
		}
	}

	public void copiar(AssetManager assets, String origem, File pasta, String nomeItem, String nome, String pacote) throws IOException {
		// no nome de pastas, $2 vira com/exemplo/app
		final File destino = new File(pasta, trocar(nomeItem, nome, pacote.replace('.', '/')));
		final String[] filhos = assets.list(origem);

		if(filhos != null && filhos.length > 0) {
			criarPasta(destino);
			for(String filho : filhos) copiar(assets, origem + "/" + filho, destino, filho, nome, pacote);
			return;
		}
		final InputStream entrada;
		try {
			entrada = assets.open(origem);
		} catch(IOException e) {
			// não abre como arquivo: é uma pasta vazia
			criarPasta(destino);
			return;
		}
		byte[] dados = lerBytes(entrada);

		if(ehTexto(nomeItem)) {
			final String texto = trocar(new String(dados, "UTF-8"), nome, pacote);
			dados = texto.getBytes("UTF-8");
		}
		criarPasta(destino.getParentFile());

		final OutputStream saida = new FileOutputStream(destino);
		try {
			saida.write(dados);
		} finally {
			saida.close();
		}
	}

	public static void criarPasta(File pasta) throws IOException {
		if(!pasta.isDirectory() && !pasta.mkdirs()) throw new IOException("não foi possível criar " + pasta.getName());
	}

	// os outros arquivos (png, jar...) são copiados sem mexer
	public static boolean ehTexto(String nome) {
		return nome.endsWith(".java") || nome.endsWith(".xml") || nome.endsWith(".auto")
			|| nome.endsWith(".json") || nome.endsWith(".txt") || nome.endsWith(".md");
	}

	public static String trocar(String texto, String nome, String pacote) {
		return texto.replace("$1", nome).replace("$2", pacote);
	}

	// lê tudo e fecha a entrada
	public static byte[] lerBytes(InputStream entrada) throws IOException {
		try {
			final ByteArrayOutputStream saida = new ByteArrayOutputStream();
			final byte[] bloco = new byte[8192];
			int lidos;
			while((lidos = entrada.read(bloco)) != -1) saida.write(bloco, 0, lidos);
			return saida.toByteArray();
		} finally {
			entrada.close();
		}
	}

	public void avisar(String texto) {
		Toast.makeText(tela, texto, Toast.LENGTH_LONG).show();
	}
}
