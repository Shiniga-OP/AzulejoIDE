package com.azulejo.tema;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.io.Reader;
import java.util.Properties;

public class Tema {
	public static final int FUNDO = 0, CLARO = 1, SOMBRA = 2, TEXTO = 3, PAINEL = 4;
	public static final String[] NOMES = {"Fundo", "Luz", "Sombra", "Texto", "Painel"};
	public static final String[] ESTILOS = {"Windows 98", "Bootloader", "Terminal"};
	public static final int[][] PRONTOS = {
		{0xFFC0C0C0, 0xFFFFFFFF, 0xFF000000, 0xFF000000, 0xFFFFFFFF},
		{0xFF0000AA, 0xFF5555FF, 0xFF000055, 0xFFFFFFFF, 0xFF000088},
		{0xFF000000, 0xFF00AA00, 0xFF005500, 0xFF00FF00, 0xFF001100}
	};
	public static final int[] cores = PRONTOS[0].clone();

	public static int borda = 2;
	public static int altura = 40;
	public static boolean embaixo = false;

	public static void def(int estilo) {
		borda = 2;
		altura = 40;
		embaixo = false;
		System.arraycopy(PRONTOS[estilo], 0, cores, 0, cores.length);
	}

	public static void carregar(Context c) {
		SharedPreferences p = c.getSharedPreferences("tema", 0);
		for(int i = 0; i < cores.length; i++) cores[i] = p.getInt(NOMES[i], cores[i]);
		borda = p.getInt("borda", borda);
		altura = p.getInt("altura_botao", altura);
		embaixo = p.getBoolean("embaixo", embaixo);
	}

	public static void salvar(Context c) {
		SharedPreferences.Editor e = c.getSharedPreferences("tema", 0).edit();
		for(int i = 0; i < cores.length; i++) e.putInt(NOMES[i], cores[i]);
		e.putInt("borda", borda);
		e.putInt("altura_botao", altura);
		e.putBoolean("embaixo", embaixo);
		e.apply();
	}

	// o que faltar no arquivo continua como está; se algo for inválido, nada muda
	public static void ler(File arquivo) throws IOException {
		Properties p = new Properties();
		Reader r = new InputStreamReader(new FileInputStream(arquivo), "UTF-8");
		try {
			p.load(r);
		} finally {
			r.close();
		}
		int[] novas = cores.clone();
		for(int i = 0; i < novas.length; i++) {
			String v = p.getProperty(NOMES[i].toLowerCase());
			if(v != null) novas[i] = Color.parseColor(v.trim()) | 0xFF000000;
		}
		int novaBorda = numero(p, "borda", borda, 1, 6);
		int novaAltura = numero(p, "altura_botao", altura, 32, 72);
		String barra = p.getProperty("barra");
		if(barra != null) embaixo = barra.trim().equals("baixo");
		borda = novaBorda;
		altura = novaAltura;
		System.arraycopy(novas, 0, cores, 0, cores.length);
	}

	private static int numero(Properties p, String chave, int padrao, int min, int max) {
		String v = p.getProperty(chave);
		if(v == null) return padrao;
		return Math.max(min, Math.min(max, Integer.parseInt(v.trim())));
	}

	public static void gravar(File arquivo) throws IOException {
		Writer w = new OutputStreamWriter(new FileOutputStream(arquivo), "UTF-8");
		try {
			for(int i = 0; i < cores.length; i++) w.write(NOMES[i].toLowerCase() + "=" + String.format("#%06X", cores[i] & 0xFFFFFF) + "\n");
			w.write("borda=" + borda + "\n");
			w.write("altura_botao=" + altura + "\n");
			w.write("barra=" + (embaixo ? "baixo" : "cima") + "\n");
		} finally {
			w.close();
		}
	}
}
