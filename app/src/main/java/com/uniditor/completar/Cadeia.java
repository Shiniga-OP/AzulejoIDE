package com.uniditor.completar;

import com.uniditor.Buffer;
import java.util.ArrayList;
import java.util.List;
/*
 * descobre o tipo do que está antes do ponto, seguindo o encadeamento:
 * "gerenciador.atual.", "Util.arquivo.copiar(x).", "midias[0].", "new File(a).", "((Botao) v).", "\"oi\"."
 */
public class Cadeia {
    // um pedaço entre pontos
    public static class Elo {
        public String nome; // null = expressão entre parênteses
        public boolean chamada;
        public int nArgs;
        public int indices; // quantos "[...]" vêm depois
        public boolean novo;
        public List<LeitorFonte.Peca> dentro; // conteúdo dos parênteses
    }

    public static class Valor {
        public String interno; // null quando é primitivo
        public int dimensoes;
        public boolean estatico; // o próprio nome da classe

        public Valor(String interno, int dimensoes, boolean estatico) {
            this.interno = interno;
            this.dimensoes = dimensoes;
            this.estatico = estatico;
        }
    }

    public final IndiceJars indice;
    public final Buffer buffer;
    public final int linha;
    public final String quem; // classe onde está o cursor, pode ser null

    public Cadeia(IndiceJars indice, Buffer buffer, int linha, String quem) {
        this.indice = indice;
        this.buffer = buffer;
        this.linha = linha;
        this.quem = quem;
    }

    // "ponto" é a coluna do "." na linha do cursor
    public Valor antesDoPonto(int ponto) {
        final StringBuilder sb = new StringBuilder();
        // pega linhas anteriores, a expressão pode estar quebrada
        for(int i = Math.max(0, linha - 15); i < linha; i++) sb.append(buffer.linha(i)).append('\n');
        sb.append(buffer.linha(linha).substring(0, ponto));
        return avaliar(LeitorFonte.separar(sb.toString()));
    }

    // tipo da expressão que termina no fim das peças, ou null
    public Valor avaliar(List<LeitorFonte.Peca> pecas) {
        final List<Elo> elos = new ArrayList<Elo>();
        int i = pecas.size() - 1;
        while(i >= 0) {
            final Elo elo = new Elo();
            while(i >= 0 && texto(pecas, i).equals("]")) {
                final int abre = abertura(pecas, i, "[", "]");
                if(abre < 0) return null;
                elo.indices++;
                i = abre - 1;
            }
            if(i >= 0 && texto(pecas, i).equals(")")) {
                final int abre = abertura(pecas, i, "(", ")");
                if(abre < 0) return null;
                elo.dentro = pecas.subList(abre + 1, i);
                elo.nArgs = contarArgumentos(elo.dentro);
                i = abre - 1;
                if(i >= 0 && texto(pecas, i).equals(">")) {
                    final int menor = abertura(pecas, i, "<", ">");
                    if(menor < 0) return null;
                    i = menor - 1;
                }
                if(i >= 0 && eNomeChamado(texto(pecas, i))) elo.chamada = true;
                else {
                    elos.add(0, elo); // só parênteses: começo da expressão
                    break;
                }
            }
            if(i < 0) return null;
            final String t = texto(pecas, i);
            if(!t.equals("\"") && !LeitorFonte.eNome(t)) return null;
            elo.nome = t;
            i--;
            elos.add(0, elo);
            if(i >= 0 && texto(pecas, i).equals("new")) {
                elo.novo = true;
                break;
            }
            if(i < 0 || !texto(pecas, i).equals(".")) break;
            i--;
        }
        if(i >= 0 && !elos.isEmpty() && texto(pecas, i).equals("new")) elos.get(0).novo = true;
        return elos.isEmpty() ? null : seguir(elos);
    }

    public static String texto(List<LeitorFonte.Peca> pecas, int i) {
        return pecas.get(i).texto;
    }

    public static boolean eNomeChamado(String s) {
        return LeitorFonte.eNome(s) && !s.equals("return") && !s.equals("if") && !s.equals("while")
            && !s.equals("for") && !s.equals("switch") && !s.equals("synchronized");
    }

    // posição do "abre" que casa com o "fecha" em i
    public static int abertura(List<LeitorFonte.Peca> pecas, int i, String abre, String fecha) {
        int nivel = 0;
        for(; i >= 0; i--) {
            if(texto(pecas, i).equals(fecha)) nivel++;
            else if(texto(pecas, i).equals(abre) && --nivel == 0) return i;
        }
        return -1;
    }

    public static int contarArgumentos(List<LeitorFonte.Peca> dentro) {
        if(dentro.isEmpty()) return 0;
        int nivel = 0;
        int n = 1;
        for(LeitorFonte.Peca p : dentro) {
            if(p.texto.equals("(") || p.texto.equals("{") || p.texto.equals("[")) nivel++;
            else if(p.texto.equals(")") || p.texto.equals("}") || p.texto.equals("]")) nivel--;
            else if(nivel == 0 && p.texto.equals(",")) n++;
        }
        return n;
    }

    public Valor seguir(List<Elo> elos) {
        Valor v;
        int i = 1;
        final Elo primeiro = elos.get(0);
        if(primeiro.novo) {
            // "new a.b.C(...)": junta os nomes até a chamada ou o índice
            final StringBuilder nome = new StringBuilder(primeiro.nome);
            Elo ultimo = primeiro;
            while(!ultimo.chamada && ultimo.indices == 0 && i < elos.size()) {
                ultimo = elos.get(i++);
                nome.append('.').append(ultimo.nome);
            }
            v = deTipo(nome.toString());
            if(!ultimo.chamada) return v == null ? null : new Valor(v.interno, ultimo.indices, false);
        } else if(primeiro.nome == null) {
            v = entreParenteses(primeiro.dentro);
        } else if(primeiro.chamada) {
            v = membroDeFora(primeiro.nome, true, primeiro.nArgs);
        } else if(primeiro.nome.equals("\"")) {
            v = new Valor("java/lang/String", 0, false);
        } else if(primeiro.nome.equals("this")) {
            v = quem == null ? null : new Valor(quem, 0, false);
        } else if(primeiro.nome.equals("super")) {
            final InfoClasse info = quem == null ? null : indice.info(quem);
            v = info == null || info.superNome == null ? null : new Valor(info.superNome, 0, false);
        } else {
            v = nomeSolto(primeiro.nome);
            if(v == null) {
                // nome completo: "java.util.Collections"
                final StringBuilder nome = new StringBuilder(primeiro.nome);
                Elo ultimo = primeiro;
                while(v == null && i < elos.size() && !elos.get(i).chamada) {
                    ultimo = elos.get(i++);
                    nome.append('.').append(ultimo.nome);
                    final String interno = indice.internoDeNome(nome.toString());
                    if(interno != null) v = new Valor(interno, 0, true);
                }
                return continuar(indexar(v, ultimo.indices), elos, i);
            }
        }
        return continuar(indexar(v, primeiro.indices), elos, i);
    }

    public Valor indexar(Valor v, int indices) {
        if(v == null || indices == 0) return v;
        if(v.dimensoes < indices) return null;
        return new Valor(v.interno, v.dimensoes - indices, false);
    }

    public Valor continuar(Valor v, List<Elo> elos, int i) {
        for(; i < elos.size() && v != null; i++) {
            final Elo elo = elos.get(i);
            if(v.dimensoes > 0) {
                if(elo.chamada && elo.nome.equals("clone")) continue;
                return null; // "length" é int: não tem membros
            }
            if(v.interno == null) return null;
            Valor proximo;
            if(!elo.chamada && elo.nome.equals("class")) proximo = new Valor("java/lang/Class", 0, false);
            else {
                proximo = membro(v.interno, elo.nome, elo.chamada, elo.nArgs);
                // classe aninhada: "View.OnClickListener", "Sugestao.Tipo"
                if(proximo == null && !elo.chamada && indice.contem(v.interno + "$" + elo.nome)) {
                    proximo = new Valor(v.interno + "$" + elo.nome, 0, true);
                }
            }
            v = indexar(proximo, elo.indices);
        }
        return v;
    }

    // "((Tipo) x)" é conversão; "(expressão)" é resolvida por dentro
    public Valor entreParenteses(List<LeitorFonte.Peca> dentro) {
        if(dentro.size() > 1 && dentro.get(0).texto.equals("(")) {
            final StringBuilder tipo = new StringBuilder();
            int i = 1;
            while(i < dentro.size() && !dentro.get(i).texto.equals(")")) tipo.append(dentro.get(i++).texto);
            if(i < dentro.size() - 1) return deTipo(tipo.toString());
        }
        return avaliar(dentro);
    }

    // "List<File>[]" -> java/util/List com 1 dimensão; primitivo fica sem interno
    public Valor deTipo(String tipo) {
        int dimensoes = 0;
        while(tipo.endsWith("[]") || tipo.endsWith("...")) {
            tipo = tipo.substring(0, tipo.length() - (tipo.endsWith("...") ? 3 : 2));
            dimensoes++;
        }
        final int menor = tipo.indexOf('<');
        if(menor >= 0) tipo = tipo.substring(0, menor);
        final String interno = LeitorFonte.resolver(indice, indice.projeto.aberta, quem, tipo);
        if(interno == null && dimensoes == 0) return null;
        return new Valor(interno, dimensoes, false);
    }

    public Valor deDescritor(String d) {
        int dimensoes = 0;
        while(d.charAt(dimensoes) == '[') dimensoes++;
        if(d.charAt(dimensoes) == 'L') return new Valor(d.substring(dimensoes + 1, d.length() - 1), dimensoes, false);
        return new Valor(null, dimensoes, false);
    }

    // variável, campo (próprio, herdado ou da classe de fora) ou nome de classe
    public Valor nomeSolto(String nome) {
        final String tipo = Declaracoes.acharTipo(buffer, linha, nome);
        if(tipo != null) return deTipo(tipo);
        final Valor campo = membroDeFora(nome, false, 0);
        if(campo != null) return campo;
        final String interno = LeitorFonte.resolver(indice, indice.projeto.aberta, quem, nome);
        return interno == null ? null : new Valor(interno, 0, true);
    }

    public Valor membroDeFora(String nome, boolean metodo, int nArgs) {
        String classe = quem;
        while(classe != null) {
            final Valor v = membro(classe, nome, metodo, nArgs);
            if(v != null) return v;
            final int p = classe.lastIndexOf('$');
            classe = p < 0 ? null : classe.substring(0, p);
        }
        return null;
    }

    // tipo do campo ou do retorno do método, procurando também no que a classe herda
    public Valor membro(String interno, String nome, boolean metodo, int nArgs) {
        InfoClasse.Membro achado = null;
        busca:
        for(String classe : indice.hierarquia(interno).keySet()) {
            final InfoClasse info = indice.info(classe);
            if(info == null) continue;
            for(InfoClasse.Membro m : metodo ? info.metodos : info.campos) {
                if(!m.nome.equals(nome) || m.eSintetico() || (metodo && m.eBridge())) continue;
                if(!metodo || Descritor.contarParametros(m.descritor) == nArgs) {
                    achado = m;
                    break busca;
                }
                if(achado == null) achado = m;
            }
        }
        if(achado == null) return null;
        return deDescritor(metodo ? Descritor.retorno(achado.descritor) : achado.descritor);
    }
}
