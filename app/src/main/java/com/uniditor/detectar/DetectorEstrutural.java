package com.uniditor.detectar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/*
 * só olha o texto, sem saber nada de tipos: parênteses, colchetes e chaves sem par,
 * string e char sem fechar, comentário de bloco sem fechar
 * ignora o que está dentro de comentário, string e char
 */
public class DetectorEstrutural implements Detector {
    @Override
    public List<Problema> analisar(String texto) {
        final List<Problema> r = new ArrayList<Problema>();
        // delimitadores ainda abertos: {caractere, linha, coluna}
        final List<int[]> pilha = new ArrayList<int[]>();
        final int n = texto.length();
        int linha = 0;
        int inicioLinha = 0;
        int i = 0;
        while(i < n) {
            final char c = texto.charAt(i);
            final char prox = i + 1 < n ? texto.charAt(i + 1) : '\0';

            if(c == '\n') {
                linha++;
                i++;
                inicioLinha = i;
                continue;
            }
            if(c == '/' && prox == '/') {
                while(i < n && texto.charAt(i) != '\n') i++;
                continue;
            }
            if(c == '/' && prox == '*') {
                final int linhaIni = linha;
                final int colIni = i - inicioLinha;
                boolean fechou = false;
                i += 2;
                while(i < n) {
                    final char d = texto.charAt(i);
                    if(d == '*' && i + 1 < n && texto.charAt(i + 1) == '/') {
                        i += 2;
                        fechou = true;
                        break;
                    }
                    if(d == '\n') {
                        linha++;
                        inicioLinha = i + 1;
                    }
                    i++;
                }
                if(!fechou) r.add(new Problema(linhaIni, colIni, colIni + 2, "Comentário sem fechar", Problema.ERRO));
                continue;
            }
            if(c == '"' || c == '\'') {
                final int colIni = i - inicioLinha;
                boolean fechou = false;
                i++;
                while(i < n) {
                    final char d = texto.charAt(i);
                    if(d == '\n') break;
                    if(d == '\\' && i + 1 < n && texto.charAt(i + 1) != '\n') {
                        i += 2;
                        continue;
                    }
                    i++;
                    if(d == c) {
                        fechou = true;
                        break;
                    }
                }
                if(!fechou) {
                    final String nome = c == '"' ? "String" : "Char";
                    r.add(new Problema(linha, colIni, i - inicioLinha, nome + " sem fechar", Problema.ERRO));
                }
                continue;
            }
            if(c == '(' || c == '[' || c == '{') {
                pilha.add(new int[]{c, linha, i - inicioLinha});
            } else if(c == ')' || c == ']' || c == '}') {
                fechar(pilha, r, c, linha, i - inicioLinha);
            }
            i++;
        }
        // o que sobrou na pilha nunca foi fechado
        for(int[] aberto : pilha) r.add(semFechar(aberto));

        Collections.sort(r, new Comparator<Problema>() {
				@Override
				public int compare(Problema a, Problema b) {
					if(a.linha != b.linha) return a.linha - b.linha;
					return a.colIni - b.colIni;
				}
			});
        return r;
    }

    // procura o par do fechamento na pilha; o que estava aberto acima dele ficou sem fechar
    // sem par nenhum, o próprio fechamento é o erro
    public void fechar(List<int[]> pilha, List<Problema> r, char c, int linha, int col) {
        final char abre = abertura(c);
        int achado = -1;
        for(int k = pilha.size() - 1; k >= 0; k--) {
            if(pilha.get(k)[0] == abre) {
                achado = k;
                break;
            }
        }
        if(achado < 0) {
            r.add(new Problema(linha, col, col + 1, "'" + c + "' sem abertura", Problema.ERRO));
            return;
        }
        while(pilha.size() - 1 > achado) r.add(semFechar(pilha.remove(pilha.size() - 1)));
        pilha.remove(achado);
    }

    public Problema semFechar(int[] aberto) {
        final String nome = "'" + (char)aberto[0] + "' sem fechamento";
        return new Problema(aberto[1], aberto[2], aberto[2] + 1, nome, Problema.ERRO);
    }

    public char abertura(char fecha) {
        switch(fecha) {
            case ')': return '(';
            case ']': return '[';
            default: return '{';
        }
    }
}
