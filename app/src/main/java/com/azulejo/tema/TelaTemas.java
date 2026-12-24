package com.azulejo.tema;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.widget.EditText;
import android.widget.Toast;
import java.io.File;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

public class TelaTemas extends View {
	private final Paint p = new Paint();
	private final Runnable aoMudar;
	private final File pasta;
	private final float h;
	private int escolhida = Tema.FUNDO;
	private int linha;

	public TelaTemas(Context c, File pasta, Runnable aoMudar) {
		super(c);
		this.aoMudar = aoMudar;
		this.pasta = pasta;
		pasta.mkdirs();
		h = 40 * getResources().getDisplayMetrics().density;
		p.setTextSize(h * 0.4f);
	}

	@Override
	protected void onDraw(Canvas c) {
		c.drawColor(Tema.cores[Tema.FUNDO]);
		for(int i = 0; i < 3; i++) item(c, i, Tema.ESTILOS[i]);
		for(int i = 0; i < 5; i++) {
			item(c, 3 + i, (i == escolhida ? "> " : "") + Tema.NOMES[i]);
			p.setColor(Tema.cores[i]);
			c.drawRect(getWidth() - h, (3 + i) * h + 8, getWidth() - 8, (4 + i) * h - 8, p);
		}
		item(c, 11, "Carregar .tema");
		item(c, 12, "Exportar .tema");
		for(int i = 0; i < 3; i++) {
			int pos = 16 - i * 8;
			int valor = (Tema.cores[escolhida] >> pos) & 0xFF;
			p.setColor(0xFF000000 | 0xFF << pos);
			c.drawRect(0, (8 + i) * h + 8, getWidth() * valor / 255f, (9 + i) * h - 8, p);
		}
	}

	private void carregarArquivo() {
		final String[] nomes = pasta.list();
		if(nomes == null || nomes.length == 0) {
			aviso("Coloque arquivos .tema em " + pasta);
			return;
		}
		new AlertDialog.Builder(getContext())
			.setTitle("Carregar tema")
			.setItems(nomes, new DialogInterface.OnClickListener() {
				@Override
				public void onClick(DialogInterface d, int qual) {
					try {
						Tema.ler(new File(pasta, nomes[qual]));
						Tema.salvar(getContext());
						invalidate();
						aoMudar.run();
					} catch(Exception e) {
						aviso("Tema inválido: " + e.getMessage());
					}
				}
			})
			.show();
	}

	private void exportar() {
		final EditText nome = new EditText(getContext());
		nome.setSingleLine(true);
		nome.setHint("Nome");

		new AlertDialog.Builder(getContext())
			.setTitle("Exportar tema")
			.setView(nome)
			.setPositiveButton("Salvar", new DialogInterface.OnClickListener() {
				@Override
				public void onClick(DialogInterface d, int qual) {
					String limpo = nome.getText().toString().trim();
					File destino = new File(pasta, limpo + ".tema");
					if(limpo.length() == 0 || limpo.indexOf('/') != -1 || destino.exists()) {
						aviso("Nome inválido ou já usado");
						return;
					}
					try {
						Tema.gravar(destino);
						aviso("Salvo em " + destino);
					} catch(Exception e) {
						aviso("Falha ao salvar: " + e.getMessage());
					}
				}
			})
			.setNegativeButton("Cancelar", null)
			.show();
	}

	private void aviso(String texto) {
		Toast.makeText(getContext(), texto, Toast.LENGTH_LONG).show();
	}

	private void item(Canvas c, int n, String texto) {
		float y = n * h;
		p.setColor(Tema.cores[Tema.CLARO]);
		c.drawRect(0, y, getWidth(), y + 3, p);
		p.setColor(Tema.cores[Tema.SOMBRA]);
		c.drawRect(0, y + h - 3, getWidth(), y + h, p);
		p.setColor(Tema.cores[Tema.TEXTO]);
		c.drawText(texto, h / 4, y + h * 0.65f, p);
	}

	@Override
	public boolean onTouchEvent(MotionEvent e) {
		int acao = e.getAction();
		if(acao == MotionEvent.ACTION_DOWN) {
			linha = (int) (e.getY() / h);
			if(linha < 3) Tema.def(linha);
			else if(linha < 8) escolhida = linha - 3;
		}
		if(linha >= 8 && linha < 11) {
			int valor = Math.max(0, Math.min(255, (int) (e.getX() * 255 / getWidth())));
			int pos = 16 - (linha - 8) * 8;
			Tema.cores[escolhida] = Tema.cores[escolhida] & ~(0xFF << pos) | valor << pos;
		}
		if(acao == MotionEvent.ACTION_UP) {
			Tema.salvar(getContext());
			if(linha == (int) (e.getY() / h)) {
				if(linha == 11) carregarArquivo();
				else if(linha == 12) exportar();
			}
		}
		invalidate();
		aoMudar.run();
		return true;
	}
}
