package com.uniditor.completar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
/*
 * lê um .java (sem compilar) e monta um InfoClasse por classe, igual ao que sai de um .class
 * só olha declarações: corpo de método e valor de campo são pulados, então código pela metade não atrapalha
 */
public class LeitorFonte {
    public static final int PUBLICO = 0x0001;
    public static final int PRIVADO = 0x0002;
    public static final int PROTEGIDO = 0x0004;
    public static final int ESTATICO = 0x0008;
    public static final int FINAL = 0x0010;
    public static final int ABSTRATO = 0x0400;

    // linhas que cada classe ocupa, pra saber onde o cursor está
    public static class Faixa {
        public String interno;
        public int inicio;
        public int fim = Integer.MAX_VALUE; // chave não fechada: vai até o fim do arquivo
    }

    public static class Fonte {
        public final Declaracoes.Imports imports = new Declaracoes.Imports();
        public final Map<String, InfoClasse> classes = new LinkedHashMap<String, InfoClasse>();
        public final List<Faixa> faixas = new ArrayList<Faixa>();

        // a classe mais interna que contém a linha, ou null
        public String classeEm(int linha) {
            String r = null;
            for(Faixa f : faixas) {
                if(linha >= f.inicio && linha <= f.fim) r = f.interno; // as internas vêm depois das externas
            }
            return r;
        }
    }

    public static class Peca {
        public final String texto;
        public final int linha;

        public Peca(String texto, int linha) {
            this.texto = texto;
            this.linha = linha;
        }
    }

    // declarações ainda com os tipos como foram escritos ("List", "View.OnClickListener", "int[]")
    public static class Membro {
        public String nome;
        public String tipo;
        public List<String> parametros; // null = campo
        public Map<String, String> genericos;
        public int marcas;
        public boolean obsoleto;
    }

    public static class Classe {
        public String interno;
        public String superior; // o "extends" como escrito
        public final List<String> interfaces = new ArrayList<String>();
        public final List<Membro> membros = new ArrayList<Membro>();
        public Map<String, String> genericos = new HashMap<String, String>();
        public int marcas;
        public String tipo; // "class", "interface", "enum" ou "@interface"
    }

    public final List<Peca> pecas;
    public int pos = 0;
    public final Fonte fonte = new Fonte();
    public final List<Classe> classes = new ArrayList<Classe>();

    public LeitorFonte(String texto) {
        pecas = separar(texto);
    }

    public static Fonte ler(String texto, IndiceJars indice) {
        final LeitorFonte leitor = new LeitorFonte(texto);
        leitor.lerArquivo();
        leitor.montar(indice);
        return leitor.fonte;
    }

    // corta o texto em nomes e símbolos, jogando fora comentários e o conteúdo de textos
    public static List<Peca> separar(String s) {
        final List<Peca> r = new ArrayList<Peca>();
        final int n = s.length();
        int linha = 0;
        int i = 0;
        while(i < n) {
            final char c = s.charAt(i);
            if(c == '\n') {
                linha++;
                i++;
            } else if(Character.isWhitespace(c)) {
                i++;
            } else if(s.startsWith("//", i)) {
                while(i < n && s.charAt(i) != '\n') i++;
            } else if(s.startsWith("/*", i)) {
                final int fim = s.indexOf("*/", i + 2);
                final int ate = fim < 0 ? n : fim + 2;
                for(; i < ate; i++) if(s.charAt(i) == '\n') linha++;
            } else if(c == '"' || c == '\'') {
                i++;
                while(i < n && s.charAt(i) != c && s.charAt(i) != '\n') {
                    if(s.charAt(i) == '\\') i++;
                    i++;
                }
                if(i < n && s.charAt(i) == c) i++;
                r.add(new Peca("\"", linha));
            } else if(Character.isJavaIdentifierPart(c)) {
                final int ini = i;
                while(i < n && Character.isJavaIdentifierPart(s.charAt(i))) i++;
                r.add(new Peca(s.substring(ini, i), linha));
            } else if(s.startsWith("...", i)) {
                r.add(new Peca("...", linha));
                i += 3;
            } else {
                r.add(new Peca(String.valueOf(c), linha));
                i++;
            }
        }
        return r;
    }

    public String ver(int adiante) {
        final int i = pos + adiante;
        return i < pecas.size() ? pecas.get(i).texto : "";
    }

    public String ver() {
        return ver(0);
    }

    public boolean acabou() {
        return pos >= pecas.size();
    }

    public boolean comer(String texto) {
        if(!ver().equals(texto)) return false;
        pos++;
        return true;
    }

    public static boolean eNome(String s) {
        return !s.isEmpty() && Character.isJavaIdentifierStart(s.charAt(0));
    }

    public String nomeComposto() {
        final StringBuilder sb = new StringBuilder();
        while(eNome(ver())) {
            sb.append(pecas.get(pos++).texto);
            if(!ver().equals(".")) break;
            pos++;
            sb.append('.');
        }
        return sb.toString();
    }

    public void lerArquivo() {
        while(!acabou()) {
            if(comer("package")) {
                fonte.imports.pacote = nomeComposto();
                comer(";");
            } else if(comer("import")) {
                final boolean estatico = comer("static");
                final String nome = nomeComposto(); // com curinga já termina em "."
                final boolean curinga = comer("*");
                comer(";");
                if(estatico || nome.isEmpty()) continue;
                if(curinga) fonte.imports.curingas.add(nome);
                else fonte.imports.exatos.add(nome);
            } else {
                lerDeclaracao(null);
            }
        }
    }

    // um membro de classe, ou uma classe solta no topo do arquivo (dona == null)
    public void lerDeclaracao(Classe dona) {
        int marcas = 0;
        boolean obsoleto = false;
        final int linha = pecas.get(pos).linha;
        while(true) {
            if(ver().equals("@") && !ver(1).equals("interface")) {
                pos++;
                final String anotacao = nomeComposto();
                if(anotacao.endsWith("Deprecated")) obsoleto = true;
                if(ver().equals("(")) pularBloco("(", ")");
            }
            else if(comer("public")) marcas |= PUBLICO;
            else if(comer("private")) marcas |= PRIVADO;
            else if(comer("protected")) marcas |= PROTEGIDO;
            else if(comer("static")) marcas |= ESTATICO;
            else if(comer("final")) marcas |= FINAL;
            else if(comer("abstract")) marcas |= ABSTRATO;
            else if(comer("synchronized") || comer("native") || comer("transient") || comer("volatile") || comer("strictfp")) continue;
            else break;
        }
        if(acabou()) return;
        if(ver().equals("{")) {
            pularBloco("{", "}"); // bloco de inicialização
            return;
        }
        if(ver().equals("class") || ver().equals("interface") || ver().equals("enum") || ver().equals("@")) {
            lerClasse(dona, marcas, linha);
            return;
        }
        if(dona == null) {
            pos++;
            return;
        }
        // dentro de interface tudo é público; os campos ainda são constantes
        final boolean deInterface = dona.tipo.equals("interface") || dona.tipo.equals("@interface");
        if(deInterface) marcas |= PUBLICO;

        Map<String, String> genericos = null;
        if(ver().equals("<")) genericos = lerGenericos();
        if(ver(1).equals("(")) {
            // construtor: não aparece nas sugestões
            pos++;
            pularBloco("(", ")");
            pularFimDeMetodo();
            return;
        }
        final String tipo = lerTipo();
        if(tipo == null || !eNome(ver())) {
            if(tipo == null) pos++; // não entendi: anda um e tenta de novo
            return;
        }
        String nome = pecas.get(pos++).texto;
        if(ver().equals("(")) {
            final Membro m = new Membro();
            m.nome = nome;
            m.genericos = genericos;
            m.marcas = marcas;
            m.obsoleto = obsoleto;
            m.parametros = lerParametros();
            m.tipo = tipo + lerColchetes();
            dona.membros.add(m);
            pularFimDeMetodo();
            return;
        }
        if(deInterface) marcas |= ESTATICO | FINAL;
        // campos: "int a, b[] = {1}, c;"
        while(true) {
            final Membro m = new Membro();
            m.nome = nome;
            m.marcas = marcas;
            m.obsoleto = obsoleto;
            m.tipo = tipo + lerColchetes();
            dona.membros.add(m);
            if(comer("=")) pularValor();
            if(ver().equals(",") && eNome(ver(1))) {
                pos++;
                nome = pecas.get(pos++).texto;
                continue;
            }
            comer(";");
            return;
        }
    }

    public void lerClasse(Classe dona, int marcas, int linha) {
        final Classe c = new Classe();
        c.tipo = comer("@") ? "@" + pecas.get(pos++).texto : pecas.get(pos++).texto;
        if(!eNome(ver())) return;
        final String nome = pecas.get(pos++).texto;
        final String pacote = fonte.imports.pacote.replace('.', '/');
        if(dona != null) c.interno = dona.interno + "$" + nome;
        else c.interno = pacote.isEmpty() ? nome : pacote + "/" + nome;
        if(!c.tipo.equals("class") && dona != null) marcas |= ESTATICO;
        if(dona != null && dona.tipo.equals("interface")) marcas |= PUBLICO | ESTATICO;
        c.marcas = marcas;
        if(dona != null) c.genericos.putAll(dona.genericos);
        if(ver().equals("<")) c.genericos.putAll(lerGenericos());

        while(!acabou() && !ver().equals("{")) {
            if(comer("extends")) {
                if(c.tipo.equals("interface")) lerLista(c.interfaces);
                else c.superior = lerTipo();
            } else if(comer("implements")) {
                lerLista(c.interfaces);
            } else {
                pos++;
            }
        }
        final Faixa faixa = new Faixa();
        faixa.interno = c.interno;
        faixa.inicio = linha;
        fonte.faixas.add(faixa);
        classes.add(c);
        if(!comer("{")) return;

        if(c.tipo.equals("enum")) lerConstantes(c, nome);
        while(!acabou()) {
            if(ver().equals("}")) {
                faixa.fim = pecas.get(pos).linha;
                pos++;
                return;
            }
            if(!comer(";")) lerDeclaracao(c);
        }
    }

    public void lerConstantes(Classe c, String nome) {
        while(eNome(ver()) || ver().equals("@")) {
            if(comer("@")) {
                nomeComposto();
                if(ver().equals("(")) pularBloco("(", ")");
                continue;
            }
            final Membro m = new Membro();
            m.nome = pecas.get(pos++).texto;
            m.tipo = nome;
            m.marcas = PUBLICO | ESTATICO | FINAL;
            c.membros.add(m);
            if(ver().equals("(")) pularBloco("(", ")");
            if(ver().equals("{")) pularBloco("{", "}");
            if(!comer(",")) break;
        }
        comer(";");
        // os métodos que todo enum ganha
        adicionarMetodo(c, "values", nome + "[]", new ArrayList<String>());
        final List<String> texto = new ArrayList<String>();
        texto.add("String");
        adicionarMetodo(c, "valueOf", nome, texto);
    }

    public void adicionarMetodo(Classe c, String nome, String tipo, List<String> parametros) {
        final Membro m = new Membro();
        m.nome = nome;
        m.tipo = tipo;
        m.parametros = parametros;
        m.marcas = PUBLICO | ESTATICO;
        c.membros.add(m);
    }

    public void lerLista(List<String> destino) {
        do {
            final String tipo = lerTipo();
            if(tipo != null) destino.add(tipo);
        } while(comer(","));
    }

    // "java.util.List<String>[]" -> "java.util.List[]", ou null se não for um tipo
    public String lerTipo() {
        while(comer("@")) nomeComposto();
        if(!eNome(ver())) return null;
        final StringBuilder sb = new StringBuilder();
        while(eNome(ver())) {
            sb.append(pecas.get(pos++).texto);
            if(ver().equals("<")) pularBloco("<", ">");
            if(!comer(".")) break;
            sb.append('.');
        }
        sb.append(lerColchetes());
        return sb.toString();
    }

    public String lerColchetes() {
        String r = "";
        while(ver().equals("[") && ver(1).equals("]")) {
            pos += 2;
            r += "[]";
        }
        return r;
    }

    // "<T, K extends View>" -> T=java.lang.Object, K=View
    public Map<String, String> lerGenericos() {
        final Map<String, String> r = new HashMap<String, String>();
        comer("<");
        while(!acabou() && !comer(">")) {
            if(!eNome(ver())) {
                if(ver().equals("{") || ver().equals("(")) break;
                pos++;
                continue;
            }
            final String nome = pecas.get(pos++).texto;
            String limite = "java.lang.Object";
            if(comer("extends")) {
                final String t = lerTipo();
                if(t != null && !t.equals(nome)) limite = t;
                while(comer("&")) lerTipo();
            }
            r.put(nome, limite);
        }
        return r;
    }

    public List<String> lerParametros() {
        final List<String> r = new ArrayList<String>();
        comer("(");
        while(!acabou() && !comer(")")) {
            if(ver().equals("{") || ver().equals("}") || ver().equals(";")) break; // ainda está sendo digitado
            if(comer("@")) {
                nomeComposto();
                if(ver().equals("(")) pularBloco("(", ")");
                continue;
            }
            if(comer("final") || comer(",")) continue;
            String tipo = lerTipo();
            if(tipo == null) {
                pos++;
                continue;
            }
            if(comer("...")) tipo += "[]";
            if(eNome(ver())) pos++;
            r.add(tipo + lerColchetes());
        }
        return r;
    }

    public void pularBloco(String abre, String fecha) {
        int nivel = 0;
        while(!acabou()) {
            final String t = pecas.get(pos++).texto;
            if(t.equals(abre)) nivel++;
            else if(t.equals(fecha) && --nivel <= 0) return;
        }
    }

    // o que vem depois dos parâmetros: throws, default e o corpo ou ";"
    public void pularFimDeMetodo() {
        while(!acabou()) {
            if(ver().equals("{")) {
                pularBloco("{", "}");
                return;
            }
            if(comer(";")) return;
            if(ver().equals("}") || ver().equals("public") || ver().equals("private") || ver().equals("protected")) return;
            pos++;
        }
    }

    // para em "," ou ";" fora de parênteses e chaves
    public void pularValor() {
        int nivel = 0;
        while(!acabou()) {
            final String t = ver();
            if(nivel == 0) {
                if(t.equals(";") || t.equals(",") || t.equals("}")) return;
                // faltou o ";": não engole o próximo membro
                if(t.equals("public") || t.equals("private") || t.equals("protected")) return;
                if(t.equals("<") && pos > 0 && pularGenericoNoValor()) continue;
            }
            if(t.equals("(") || t.equals("{") || t.equals("[")) nivel++;
            else if(t.equals(")") || t.equals("}") || t.equals("]")) nivel--;
            pos++;
        }
    }

    // "new HashMap<String, Integer>()": a vírgula de dentro não separa campos
    public boolean pularGenericoNoValor() {
        final String antes = pecas.get(pos - 1).texto;
        if(!antes.equals(".") && !(eNome(antes) && Character.isUpperCase(antes.charAt(0)))) return false;
        int nivel = 0;
        for(int i = 0; pos + i < pecas.size(); i++) {
            final String t = ver(i);
            if(t.equals("<")) nivel++;
            else if(t.equals(">")) {
                if(--nivel == 0) {
                    pos += i + 1;
                    return true;
                }
            } else if(!eNome(t) && ".,?[]&".indexOf(t) < 0) return false;
        }
        return false;
    }

    // segunda passada: com todas as classes do arquivo conhecidas, resolve os tipos e monta os InfoClasse
    public void montar(IndiceJars indice) {
        // primeiro registra os nomes, pra uma classe do arquivo achar a outra
        for(Classe c : classes) fonte.classes.put(c.interno, new InfoClasse());

        for(Classe c : classes) {
            final InfoClasse info = fonte.classes.get(c.interno);
            info.nome = c.interno;
            info.marcas = c.marcas;
            if(c.tipo.equals("enum")) info.superNome = "java/lang/Enum";
            else if(c.superior == null) info.superNome = "java/lang/Object";
            else info.superNome = interno(indice, c, null, c.superior);

            info.interfaces = new String[c.interfaces.size()];
            for(int i = 0; i < info.interfaces.length; i++) info.interfaces[i] = interno(indice, c, null, c.interfaces.get(i));

            final List<InfoClasse.Membro> campos = new ArrayList<InfoClasse.Membro>();
            final List<InfoClasse.Membro> metodos = new ArrayList<InfoClasse.Membro>();
            for(Membro m : c.membros) {
                if(m.parametros == null) {
                    campos.add(new InfoClasse.Membro(m.nome, descritor(indice, c, m.genericos, m.tipo), m.marcas, m.obsoleto));
                    continue;
                }
                final StringBuilder sb = new StringBuilder("(");
                for(String p : m.parametros) sb.append(descritor(indice, c, m.genericos, p));
                sb.append(')').append(descritor(indice, c, m.genericos, m.tipo));
                metodos.add(new InfoClasse.Membro(m.nome, sb.toString(), m.marcas, m.obsoleto));
            }
            info.campos = campos.toArray(new InfoClasse.Membro[campos.size()]);
            info.metodos = metodos.toArray(new InfoClasse.Membro[metodos.size()]);
        }
    }

    public String descritor(IndiceJars indice, Classe c, Map<String, String> genericos, String tipo) {
        final StringBuilder sb = new StringBuilder();
        while(tipo.endsWith("[]")) {
            sb.append('[');
            tipo = tipo.substring(0, tipo.length() - 2);
        }
        if(tipo.equals("void")) sb.append('V');
        else if(tipo.equals("boolean")) sb.append('Z');
        else if(tipo.equals("byte")) sb.append('B');
        else if(tipo.equals("char")) sb.append('C');
        else if(tipo.equals("short")) sb.append('S');
        else if(tipo.equals("int")) sb.append('I');
        else if(tipo.equals("long")) sb.append('J');
        else if(tipo.equals("float")) sb.append('F');
        else if(tipo.equals("double")) sb.append('D');
        else sb.append('L').append(interno(indice, c, genericos, tipo)).append(';');
        return sb.toString();
    }

    // nome escrito -> nome interno; se não achar em lugar nenhum fica como está
    public String interno(IndiceJars indice, Classe c, Map<String, String> genericos, String tipo) {
        String limite = genericos == null ? null : genericos.get(tipo);
        if(limite == null) limite = c.genericos.get(tipo);
        if(limite != null) tipo = limite;
        final String r = resolver(indice, fonte, c.interno, tipo);
        return r != null ? r : tipo.replace('.', '/');
    }

    /*
     * mesma ordem do Java: classes do próprio arquivo, import exato, mesmo pacote, java.lang e imports com *
     * "dentro" é a classe onde o nome foi escrito (pode ser null)
     */
    public static String resolver(IndiceJars indice, Fonte fonte, String dentro, String nome) {
        final int ponto = nome.indexOf('.');
        final String primeiro = ponto < 0 ? nome : nome.substring(0, ponto);
        final String resto = ponto < 0 ? "" : nome.substring(ponto).replace('.', '$');
        final String pacote = fonte.imports.pacote.isEmpty() ? "" : fonte.imports.pacote.replace('.', '/') + "/";

        String externa = dentro;
        while(externa != null) {
            final String interna = externa + "$" + primeiro;
            if(fonte.classes.containsKey(interna)) return interna + resto;
            final int cifrao = externa.lastIndexOf('$');
            externa = cifrao < 0 ? null : externa.substring(0, cifrao);
        }
        if(fonte.classes.containsKey(pacote + primeiro)) return pacote + primeiro + resto;

        for(String exato : fonte.imports.exatos) {
            if(!exato.equals(primeiro) && !exato.endsWith("." + primeiro)) continue;
            final String r = indice.internoDeNome(exato + (ponto < 0 ? "" : nome.substring(ponto)));
            if(r != null) return r;
        }
        if(indice.contem(pacote + primeiro)) return pacote + primeiro + resto;
        if(indice.contem("java/lang/" + primeiro)) return "java/lang/" + primeiro + resto;
        for(String curinga : fonte.imports.curingas) {
            final String r = indice.internoDeNome(curinga + nome);
            if(r != null) return r;
        }
        // nome completo escrito direto no código
        return ponto < 0 ? null : indice.internoDeNome(nome);
    }
}
