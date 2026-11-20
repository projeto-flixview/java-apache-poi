package school.sptech;

public class Filme extends Titulos {
    private String duracao;

    public Filme(Integer id, String tipo, String titulo, String tituloOrig, String sinopse,
                 String dtLancamento, Double nota, Integer qtdVotos, Double popularidade,
                 String generos, String classificacao, String diretores, String roteiristas,
                 String elenco, String camPoster, String linguagemOrig, String duracao) {
        super(id, tipo, titulo, tituloOrig, sinopse, dtLancamento, nota, qtdVotos,
                popularidade, generos, classificacao, diretores, roteiristas,
                elenco, camPoster, linguagemOrig);
        this.duracao = duracao;
    }

    public String getDuracao() {
        return duracao;
    }

    public void setDuracao(String duracao) {
        this.duracao = duracao;
    }
}
