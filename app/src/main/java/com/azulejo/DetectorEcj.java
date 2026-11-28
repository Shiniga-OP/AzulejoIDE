package com.azulejo;

import com.apkc.compilacao.AnalisadorEcj;
import com.uniditor.detectar.Detector;
import com.uniditor.detectar.DetectorEstrutural;
import com.uniditor.detectar.Problema;
import java.util.ArrayList;
import java.util.List;
/*
 * liga o editor(Detector) ao analisador do apkc: o uniditor e o apkc não se conhecem, só o app conhece os dois
 * enquanto o analisador não ficou pronto (ele indexa os jars numa thread) usa o detector estrutural
 */
public class DetectorEcj implements Detector {
	public volatile AnalisadorEcj analisador;
	public final Detector reserva = new DetectorEstrutural();

	@Override
	public List<Problema> analisar(String texto) {
		final AnalisadorEcj a = analisador;
		if(a == null) return reserva.analisar(texto);
		final List<Problema> r = new ArrayList<Problema>();
		for(AnalisadorEcj.Achado x : a.analisar(texto)) {
			r.add(new Problema(x.linha, x.colIni, x.colFim, x.mensagem, x.erro ? Problema.ERRO : Problema.AVISO));
		}
		return r;
	}
}
