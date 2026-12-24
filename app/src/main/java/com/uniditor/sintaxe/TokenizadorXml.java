package com.uniditor.sintaxe;

import com.uniditor.graficos.Cor;
import java.util.ArrayList;
import java.util.List;

public class TokenizadorXml implements Tokenizador {
    public int COR_MARCA = 0xFFE06C75;
    public int COR_ATRIBUTO = 0xFFD19A66;
    public int COR_STRING = Cor.VERDE;
    public int COR_COMENTARIO = 0xFF5C6370;
    public int COR_SEPARADOR = 0xFF56B6C2;
    public int COR_TEXTO = 0xFFABB2BF;
    public final List<Token> cores = new ArrayList<Token>();
    public boolean emComentario = false;

    @Override
    public void reiniciar() {
        emComentario = false;
    }

    @Override
    public Token[] tokenizar(String linha) {
        cores.clear();
        final int n = linha.length();
        int i = 0;
        char anterior = ' '; // último caractere que não é espaço

        while(i < n) {
            final char c = linha.charAt(i);

            if(emComentario || linha.startsWith("<!--", i)) {
                final int fim = linha.indexOf("-->", emComentario ? i : i + 4);
                emComentario = fim < 0;
                final int ate = fim < 0 ? n : fim + 3;
                cores.add(new Token(i, ate, COR_COMENTARIO, false, true));
                i = ate;
                continue;
            }
            if(c == ' ' || c == '\t') {
                i++;
                continue;
            }
            // abre ou fecha marca, junto com o nome dela
            if(c == '<') {
                int ate = i + 1;
                if(ate < n && (linha.charAt(ate) == '/' || linha.charAt(ate) == '?')) ate++;
                cores.add(new Token(i, ate, COR_SEPARADOR));
                final int fimNome = fimDoNome(linha, ate);
                if(fimNome > ate) cores.add(new Token(ate, fimNome, COR_MARCA, true, false));
                i = fimNome;
                anterior = 'a';
                continue;
            }
            if(c == '>' || c == '/' || c == '?' || c == '=') {
                cores.add(new Token(i, i + 1, COR_SEPARADOR));
                anterior = c;
                i++;
                continue;
            }
            // aspas só são string depois de =, assim um apóstrofo no texto não atrapalha
            if((c == '"' || c == '\'') && anterior == '=') {
                final int fim = linha.indexOf(c, i + 1);
                final int ate = fim < 0 ? n : fim + 1;
                cores.add(new Token(i, ate, COR_STRING));
                i = ate;
                anterior = c;
                continue;
            }
            int ate = fimDoNome(linha, i);
            if(ate == i) ate = i + 1;
            int proximo = ate;
            while(proximo < n && linha.charAt(proximo) == ' ') proximo++;
            final boolean atributo = proximo < n && linha.charAt(proximo) == '=';
            cores.add(new Token(i, ate, atributo ? COR_ATRIBUTO : COR_TEXTO));
            anterior = linha.charAt(ate - 1);
            i = ate;
        }
        return cores.toArray(new Token[0]);
    }

    public int fimDoNome(String linha, int i) {
        while(i < linha.length() && (Character.isLetterOrDigit(linha.charAt(i)) || "_-.:".indexOf(linha.charAt(i)) >= 0)) i++;
        return i;
    }
}
