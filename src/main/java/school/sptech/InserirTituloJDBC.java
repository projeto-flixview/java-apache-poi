package school.sptech;

import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Date;
import java.util.List;

public class InserirTituloJDBC {

    private final JdbcTemplate connection;
    private int filmesInseridos = 0;
    private int seriesInseridas = 0;
    private int titulosProcessados   = 0;

    public InserirTituloJDBC(JdbcTemplate connection) {
        this.connection = connection;
    }

    public void inserir(Titulos titulo) {
        String sqlTitulo = "INSERT INTO titulo (idTitulo, title, original_title, original_language, overview, popularity, poster_path, release_date, vote_average, vote_count, duration, episodes, seasons) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        Date data = null;
        String sqlVerificar = "SELECT COUNT(*) FROM titulo WHERE idTitulo = ?";
        Integer quantidade = connection.queryForObject(sqlVerificar, Integer.class, titulo.getId());
        Integer episodes = null;
        Integer seasons = null;
        Integer duration = null;

        if (titulo instanceof Filme) {
            Filme filme = (Filme) titulo;
            duration = converterContagem(filme.getDuracao());
        }

        if (titulo instanceof Serie) {
            Serie serie = (Serie) titulo;
            episodes = converterContagem(serie.getTotalEps());
            seasons = converterContagem(serie.getTemporadas());
        }

        if (titulo.getDtLancamento() != null && !titulo.getDtLancamento().isBlank()) {
            data = Date.valueOf(titulo.getDtLancamento());
        }

        if (Integer.valueOf(0).equals(quantidade)) {
            connection.update(sqlTitulo,
                    titulo.getId(),
                    titulo.getTitulo(),
                    titulo.getTituloOrig(),
                    titulo.getLinguagemOrig(),
                    titulo.getSinopse(),
                    titulo.getPopularidade(),
                    titulo.getCamPoster(),
                    data,
                    titulo.getNota(),
                    titulo.getQtdVotos(),
                    duration,
                    episodes,
                    seasons
            );

            salvarLog("[INFO] Título inserido: " + titulo.getTitulo(), "SUCESSO", "InserirTituloJDBC", 3);

            if (titulo.getDiretores() != null && !titulo.getDiretores().isBlank()) {
                String[] diretores = titulo.getDiretores().split(",");

                for (String diretor : diretores) {
                    String nomeDiretor = diretor.trim();
                    String sqlDiretor = "SELECT idDiretor FROM diretores WHERE nome = ?";
                    List<Integer> ids = connection.queryForList(sqlDiretor, Integer.class, nomeDiretor);

                    if (ids.isEmpty()){
                        String sqlNewDiretor = "INSERT INTO diretores (nome) VALUES (?)";
                        connection.update(sqlNewDiretor, nomeDiretor);
                        String msg = "[INFO] Diretor " + nomeDiretor + " inserido no banco";
                        Main.log(msg);
                        salvarLog(msg, "SUCESSO", "InserirTituloJDBC", 3);
                        ids = connection.queryForList(sqlDiretor, Integer.class, nomeDiretor);
                    }

                    Integer idDiretor = ids.get(0);
                    String sqlRelacao = "INSERT INTO titulo_diretores (fkTitulo, fkDiretor) VALUES (?, ?)";
                    connection.update(sqlRelacao, titulo.getId(), idDiretor);
;                }
            }
            if (titulo.getElenco() != null && !titulo.getElenco().isBlank()) {
                String[] elenco = titulo.getElenco().split(",");

                for (String ator : elenco) {
                    String nomeAtor = ator.trim();
                    String sqlAtor = "SELECT idAtor FROM elenco WHERE nome = ?";
                    List<Integer> ids = connection.queryForList(sqlAtor, Integer.class, nomeAtor);

                    if (ids.isEmpty()){
                        String sqlNewAtor = "INSERT INTO elenco (nome) VALUES (?)";
                        connection.update(sqlNewAtor, nomeAtor);
                        String msg = "[INFO] Ator " + nomeAtor + " inserido no banco";
                        Main.log(msg);
                        salvarLog(msg, "SUCESSO", "InserirTituloJDBC", 3);
                        ids = connection.queryForList(sqlAtor, Integer.class, nomeAtor);
                    }

                    Integer idElenco = ids.get(0);
                    String sqlRelacao = "INSERT IGNORE INTO titulo_elenco (fkTitulo, fkElenco) VALUES (?, ?)";
                    connection.update(sqlRelacao, titulo.getId(), idElenco);
                }
            }

            if (titulo.getGeneros() != null && !titulo.getGeneros().isBlank()) {
                String[] generos = titulo.getGeneros().split(",");

                for (int i = 0; i < generos.length; i++) {
                    String nomeGenero = generos[i].trim();
                    String sqlGenero = "SELECT idGenero FROM genero WHERE nome = ?";
                    List<Integer> ids = connection.queryForList(sqlGenero, Integer.class, nomeGenero);
                    if (ids.isEmpty()) {
                        System.out.println();
                        String msg = "[INFO] Gênero não encontrado no banco: " + nomeGenero;
                        Main.logErro(msg);
                        salvarLog(msg, "FALHA", "InserirTituloJDBC", 4);
                    } else {
                        Integer idGenero = ids.get(0);
                        String sqlRelacao = "INSERT IGNORE INTO titulo_genero (fkTitulo, fkGenero) VALUES (?, ?)";
                        connection.update(sqlRelacao, titulo.getId(), idGenero);
                    }
                }
            }
            if (titulo.getTipo().equalsIgnoreCase("Filme")) {
                filmesInseridos++;
                System.out.print("\r" + Main.getDataHora() + " [INFO] Filmes inseridos: " + filmesInseridos);
            } else {
                seriesInseridas++;
                System.out.print("\r" + Main.getDataHora() + " [INFO] Séries inseridas: " + seriesInseridas);
            }
        } else {
            Main.log("[INFO] Título " + titulo.getTitulo() + " já cadastrado no Banco de Dados...");
        }
    }

    private Integer converterContagem(String valor) {
        return valor == null || valor.isBlank() ? null : Integer.valueOf(valor);
    }

    private void salvarLog(String msg, String statusLog, String source, int typeLog) {
        String sqlLog = "INSERT INTO log_Java (msg, statusLog, created_by, source, typeLog) VALUES (?, ?, ?, ?, ?)";
        connection.update(sqlLog, msg, statusLog, "sistema", source, typeLog);
    }


    public int getFilmesInseridos() {
        return filmesInseridos;
    }

    public int getSeriesInseridas() {
        return seriesInseridas;
    }

    public int getTitulosProcessados() {
        return titulosProcessados;
    }
}