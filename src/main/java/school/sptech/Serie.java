package school.sptech;

public class Serie extends Titulos {
    private String temporadas;
    private String totalEps;

    public Serie(Integer id, String tipo, String titulo, String tituloOrig, String sinopse,
                 String dtLancamento, Double nota, Integer qtdVotos, Double popularidade,
                 String generos, String classificacao, String diretores, String roteiristas,
                 String elenco, String camPoster, String linguagemOrig,
                 String temporadas, String totalEps) {
        super(id, tipo, titulo, tituloOrig, sinopse, dtLancamento, nota, qtdVotos,
                popularidade, generos, classificacao, diretores, roteiristas,
                elenco, camPoster, linguagemOrig);
        this.temporadas = temporadas;
        this.totalEps = totalEps;
    }

    public String getTemporadas() {
        return temporadas;
    }

    public void setTemporadas(String temporadas) {
        this.temporadas = temporadas;
    }

    public String getTotalEps() {
        return totalEps;
    }

    public void setTotalEps(String totalEps) {
        this.totalEps = totalEps;
    }
}