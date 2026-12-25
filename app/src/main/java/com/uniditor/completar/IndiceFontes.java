package com.uniditor.completar;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
/*
 * o mesmo que o IndiceJars faz com os .class, só que com os .java do projeto:
 * cada arquivo só é lido quando alguém pede a classe, e é relido quando muda no disco
 * o arquivo aberto no editor vale mais que o do disco (mesmo sem salvar)
 */
public class IndiceFontes {
    public static class Lido {
        public long modificado;
        public long tamanho;
        public LeitorFonte.Fonte fonte;
    }

    public final IndiceJars indice;
    public volatile List<File> pastas = new ArrayList<File>();
    public final Map<String, Lido> lidos = new ConcurrentHashMap<String, Lido>(); // caminho -> arquivo lido
    public volatile LeitorFonte.Fonte aberta;
    public volatile String textoAberto;

    public IndiceFontes(IndiceJars indice) {
        this.indice = indice;
    }

    // lê o texto que está no editor (só de novo quando ele muda)
    public LeitorFonte.Fonte abrir(String texto) {
        if(aberta == null || !texto.equals(textoAberto)) {
            aberta = null; // o texto velho não pode responder pelo novo
            aberta = LeitorFonte.ler(texto, indice);
            textoAberto = texto;
        }
        return aberta;
    }

    // "com/azulejo/Foo$Bar" mora em com/azulejo/Foo.java
    public File arquivoDe(String interno) {
        final int cifrao = interno.indexOf('$');
        final String caminho = (cifrao < 0 ? interno : interno.substring(0, cifrao)) + ".java";
        for(File pasta : pastas) {
            final File arquivo = new File(pasta, caminho);
            if(arquivo.isFile()) return arquivo;
        }
        return null;
    }

    public boolean contem(String interno) {
        final LeitorFonte.Fonte f = aberta;
        if(f != null && f.classes.containsKey(interno)) return true;
        return arquivoDe(interno) != null;
    }

    public InfoClasse info(String interno) {
        final LeitorFonte.Fonte f = aberta;
        if(f != null) {
            final InfoClasse info = f.classes.get(interno);
            if(info != null) return info;
        }
        final LeitorFonte.Fonte doDisco = ler(arquivoDe(interno));
        return doDisco == null ? null : doDisco.classes.get(interno);
    }

    public LeitorFonte.Fonte ler(File arquivo) {
        if(arquivo == null) return null;
        final String caminho = arquivo.getAbsolutePath();
        final long modificado = arquivo.lastModified();
        final long tamanho = arquivo.length();
        Lido lido = lidos.get(caminho);
        if(lido != null && lido.modificado == modificado && lido.tamanho == tamanho) return lido.fonte;
        try {
            lido = new Lido();
            lido.modificado = modificado;
            lido.tamanho = tamanho;
            lido.fonte = LeitorFonte.ler(conteudo(arquivo), indice);
            lidos.put(caminho, lido);
            return lido.fonte;
        } catch(IOException e) {
            System.out.println("[ERRO]: ao ler " + arquivo.getName() + ": " + e.getMessage());
            return null;
        }
    }

    public static String conteudo(File arquivo) throws IOException {
        final FileInputStream entrada = new FileInputStream(arquivo);
        try {
            final ByteArrayOutputStream saida = new ByteArrayOutputStream();
            final byte[] bloco = new byte[8192];
            int n;
            while((n = entrada.read(bloco)) > 0) saida.write(bloco, 0, n);
            return saida.toString("UTF-8");
        } finally {
            entrada.close();
        }
    }

    // nomes das classes internas diretas de uma classe do projeto
    public List<String> aninhadas(String interno) {
        final List<String> r = new ArrayList<String>();
        LeitorFonte.Fonte f = aberta;
        if(f == null || !f.classes.containsKey(interno)) f = ler(arquivoDe(interno));
        if(f == null) return r;
        final String base = interno + "$";
        for(String nome : f.classes.keySet()) {
            if(nome.startsWith(base) && nome.indexOf('$', base.length()) < 0) r.add(nome.substring(base.length()));
        }
        return r;
    }
}
