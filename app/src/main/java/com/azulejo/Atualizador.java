package com.azulejo;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Build;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import org.json.JSONArray;
import org.json.JSONObject;

public class Atualizador {
	public static final String ENDERECO = "https://raw.githubusercontent.com/Shiniga-OP/AzulejoIDE/inicio/dados/att.json";
	public final InicioActivity tela;

	public Atualizador(InicioActivity tela) {
		this.tela = tela;
	}

	// baixa o android.jar se faltar e avisa se tiver versão nova
	public void verificar(final Runnable aoBaixarJar) {
		new Thread(new Runnable() {
				@Override
				public void run() {
					try {
						ByteArrayOutputStream saida = new ByteArrayOutputStream();
						copiar(ENDERECO, saida, null);
						final JSONObject att = new JSONObject(saida.toString("UTF-8"));

						final File jar = new File(tela.androidJar);
						if(!jar.isFile()) {
							avisar("Baixando android.jar...");
							baixar(att.getJSONObject("androidJar"), jar);
							avisar("android.jar baixado");
							aoBaixarJar.run();
						}

						String atual = tela.getPackageManager().getPackageInfo(tela.getPackageName(), 0).versionName;
						final String nova = att.getString("versaoNome");
						if(atual != null && maisNova(nova, atual) && compativel(att.optJSONArray("arquiteturas"))) {
							oferecer(nova, mudancas(att.optJSONArray("msg")), att.getJSONObject("apk"));
						}
					} catch(Exception e) {
						System.out.println("[ERRO]: ao verificar atualização: " + e);
					}
				}
			}).start();
	}

	public void oferecer(final String versao, final String mudancas, final JSONObject apk) {
		tela.runOnUiThread(new Runnable() {
				@Override
				public void run() {
					if(tela.isFinishing()) return;

					new AlertDialog.Builder(tela)
						.setTitle("Atualização " + versao)
						.setMessage(mudancas + "Baixar e instalar?")
						.setNegativeButton("Depois", null)
						.setPositiveButton("Atualizar", new DialogInterface.OnClickListener() {
							@Override
							public void onClick(DialogInterface d, int qual) {
								instalar(apk);
							}
						})
						.show();
				}
			});
	}

	// uma linha do aviso para cada item de "msg"; sem "msg" fica vazio
	public static String mudancas(JSONArray msg) {
		final StringBuilder sb = new StringBuilder();
		if(msg != null) {
			for(int i = 0; i < msg.length(); i++) sb.append("• ").append(msg.optString(i)).append('\n');
		}
		if(sb.length() > 0) sb.append('\n');
		return sb.toString();
	}

	public void instalar(final JSONObject apk) {
		avisar("Baixando atualização...");
		new Thread(new Runnable() {
				@Override
				public void run() {
					try {
						final File destino = new File(InicioActivity.raiz, "atualizacao.apk");
						baixar(apk, destino);
						tela.runOnUiThread(new Runnable() {
								@Override
								public void run() {
									tela.instalar(destino);
								}
							});
					} catch(Exception e) {
						System.out.println("[ERRO]: ao baixar atualização: " + e);
						avisar("Falha ao baixar a atualização");
					}
				}
			}).start();
	}

	public void avisar(final String texto) {
		tela.runOnUiThread(new Runnable() {
				@Override
				public void run() {
					Toast.makeText(tela, texto, Toast.LENGTH_SHORT).show();
				}
			});
	}

	// grava num .tmp, confere o sha256 e só então renomeia
	public static void baixar(JSONObject item, File destino) throws Exception {
		File temporario = new File(destino.getPath() + ".tmp");
		MessageDigest sha = MessageDigest.getInstance("SHA-256");
		boolean ok = false;
		try {
			OutputStream saida = new FileOutputStream(temporario);
			try {
				copiar(item.getString("url"), saida, sha);
			} finally {
				saida.close();
			}
			StringBuilder hex = new StringBuilder();
			for(byte b : sha.digest()) hex.append(String.format("%02x", b & 0xFF));
			if(!hex.toString().equalsIgnoreCase(item.getString("sha256"))) throw new IOException("sha256 não confere");
			if(destino.exists()) destino.delete();
			if(!temporario.renameTo(destino)) throw new IOException("não foi possível renomear " + temporario);
			ok = true;
		} finally {
			if(!ok) temporario.delete();
		}
	}

	public static void copiar(String endereco, OutputStream saida, MessageDigest sha) throws IOException {
		HttpURLConnection conexao = (HttpURLConnection) new URL(endereco).openConnection();
		conexao.setConnectTimeout(15000);
		conexao.setReadTimeout(30000);
		try {
			if(conexao.getResponseCode() != 200) throw new IOException("HTTP " + conexao.getResponseCode() + " em " + endereco);
			InputStream entrada = conexao.getInputStream();
			try {
				byte[] bloco = new byte[8192];
				int lidos;
				while((lidos = entrada.read(bloco)) != -1) {
					saida.write(bloco, 0, lidos);
					if(sha != null) sha.update(bloco, 0, lidos);
				}
			} finally {
				entrada.close();
			}
		} finally {
			conexao.disconnect();
		}
	}

	public static boolean maisNova(String nova, String atual) {
		String[] a = nova.split("\\.");
		String[] b = atual.split("\\.");
		for(int i = 0; i < Math.max(a.length, b.length); i++) {
			int x = i < a.length ? Integer.parseInt(a[i]) : 0;
			int y = i < b.length ? Integer.parseInt(b[i]) : 0;
			if(x != y) return x > y;
		}
		return false;
	}

	// sem a lista no json, serve pra qualquer aparelho
	public static boolean compativel(JSONArray lista) {
		if(lista == null) return true;

		String[] abis = Build.VERSION.SDK_INT >= 21 ? Build.SUPPORTED_ABIS : new String[] {Build.CPU_ABI, Build.CPU_ABI2};
		for(int i = 0; i < lista.length(); i++) {
			for(String abi : abis) {
				if(abi.equals(lista.optString(i))) return true;
			}
		}
		return false;
	}
}
