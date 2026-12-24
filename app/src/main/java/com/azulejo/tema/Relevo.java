package com.azulejo.tema;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

// borda afundada com o fundo na cor do painel
public class Relevo extends Drawable {
	private final Paint p = new Paint();
	private final float densidade;

	public Relevo(float densidade) {
		this.densidade = densidade;
	}

	@Override
	public void draw(Canvas c) {
		Rect r = getBounds();
		float e = Tema.borda * densidade;
		p.setColor(Tema.cores[Tema.PAINEL]);
		c.drawRect(r, p);
		p.setColor(Tema.cores[Tema.SOMBRA]);
		c.drawRect(r.left, r.top, r.right, r.top + e, p);
		c.drawRect(r.left, r.top, r.left + e, r.bottom, p);
		p.setColor(Tema.cores[Tema.CLARO]);
		c.drawRect(r.left, r.bottom - e, r.right, r.bottom, p);
		c.drawRect(r.right - e, r.top, r.right, r.bottom, p);
	}

	@Override
	public void setAlpha(int alfa) {}

	@Override
	public void setColorFilter(ColorFilter filtro) {}

	@Override
	public int getOpacity() {
		return PixelFormat.OPAQUE;
	}
}
