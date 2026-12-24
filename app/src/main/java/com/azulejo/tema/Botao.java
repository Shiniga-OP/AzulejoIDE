package com.azulejo.tema;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

public class Botao extends View {
	private final Paint p = new Paint();
	private final String titulo;
	private final float densidade;

	public Botao(Context c, String titulo) {
		super(c);
		this.titulo = titulo;
		densidade = getResources().getDisplayMetrics().density;
		p.setTextSize(13 * densidade);
		p.setTextAlign(Paint.Align.CENTER);
	}

	@Override
	protected void onMeasure(int l, int a) {
		setMeasuredDimension(MeasureSpec.getSize(l), (int) (Tema.altura * densidade));
	}

	@Override
	protected void onDraw(Canvas c) {
		int l = getWidth();
		int a = getHeight();
		float e = Tema.borda * densidade;
		boolean apertado = isPressed();
		c.drawColor(Tema.cores[Tema.FUNDO]);
		p.setColor(Tema.cores[apertado ? Tema.SOMBRA : Tema.CLARO]);
		c.drawRect(0, 0, l, e, p);
		c.drawRect(0, 0, e, a, p);
		p.setColor(Tema.cores[apertado ? Tema.CLARO : Tema.SOMBRA]);
		c.drawRect(0, a - e, l, a, p);
		c.drawRect(l - e, 0, l, a, p);
		p.setColor(Tema.cores[Tema.TEXTO]);
		c.drawText(titulo, l / 2f, a / 2f + 5 * densidade, p);
	}

	@Override
	protected void drawableStateChanged() {
		super.drawableStateChanged();
		invalidate();
	}
}
