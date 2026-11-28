package com.uniditor.detectar;

public class Problema {
    public static final int ERRO = 0;
    public static final int AVISO = 1;

    public final int linha;
    public final int colIni; // coluna onde começa o trecho
    public final int colFim; // coluna logo depois do trecho
    public final String mensagem;
    public final int gravidade;

    public Problema(int linha, int colIni, int colFim, String mensagem, int gravidade) {
        this.linha = linha;
        this.colIni = colIni;
        this.colFim = colFim;
        this.mensagem = mensagem;
        this.gravidade = gravidade;
    }
}
