package com.uniditor.sintaxe;

import com.uniditor.graficos.Cor;
import java.util.ArrayList;
import java.util.List;

public class TokenizadorAuto implements Tokenizador {
    public int COR_CHAVE = 0xFFE06C75;
    public int COR_STRING = Cor.VERDE;
    public int COR_NUMERO = 0xFFD19A66;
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

        while(i < n) {
            final char c = linha.charAt(i);
            // só começa comentário no início ou depois de espaço, pra libs/*.jar não virar um
            final boolean solto = i == 0 || Character.isWhitespace(linha.charAt(i - 1));

            if(emComentario || (solto && linha.startsWith("/*", i))) {
                final int fim = linha.indexOf("*/", emComentario ? i : i + 2);
                emComentario = fim < 0;
                final int ate = fim < 0 ? n : fim + 2;
                cores.add(new Token(i, ate, COR_COMENTARIO, false, true));
                i = ate;
                continue;
            }
            if(solto && linha.startsWith("//", i)) {
                cores.add(new Token(i, n, COR_COMENTARIO, false, true));
                break;
            }
            if(Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if("{}[](),:=;".indexOf(c) >= 0) {
                cores.add(new Token(i, i + 1, COR_SEPARADOR));
                i++;
                continue;
            }
            int ate = i + 1;
            if(c == '"' || c == '\'') {
                while(ate < n && linha.charAt(ate) != c) {
                    if(linha.charAt(ate) == '\\') ate++;
                    ate++;
                }
                ate = Math.min(ate + 1, n);
            } else {
                while(ate < n && !Character.isWhitespace(linha.charAt(ate)) && "{}[](),:=;\"'".indexOf(linha.charAt(ate)) < 0) ate++;
            }
            int proximo = ate;
            while(proximo < n && Character.isWhitespace(linha.charAt(proximo))) proximo++;

            int cor = COR_TEXTO;
            if(proximo < n && ":={[".indexOf(linha.charAt(proximo)) >= 0) cor = COR_CHAVE;
            else if(c == '"' || c == '\'') cor = COR_STRING;
            else if(Character.isDigit(c)) cor = COR_NUMERO;
            cores.add(new Token(i, ate, cor));
            i = ate;
        }
        return cores.toArray(new Token[0]);
    }
}
