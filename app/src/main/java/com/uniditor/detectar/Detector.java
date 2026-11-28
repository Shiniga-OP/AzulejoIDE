package com.uniditor.detectar;

import java.util.List;

public interface Detector {
    /*
     * recebe o texto inteiro do arquivo e devolve os problemas achados (lista vazia se não há)
     * recebe String e não o Buffer: a String não muda, então a análise pode rodar em outra thread
     */
    List<Problema> analisar(String texto);
}
