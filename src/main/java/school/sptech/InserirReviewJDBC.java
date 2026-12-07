
package school.sptech;

import org.springframework.jdbc.core.JdbcTemplate;

public class InserirReviewJDBC {

    private final JdbcTemplate connection;
    private int reviewsInseridas = 0;
    private int reviewsProcessadas =0;

    public InserirReviewJDBC(JdbcTemplate connection) {
        this.connection = connection;
    }

    public boolean tituloExiste(Integer idTitulo) {
        String sql = "SELECT COUNT(*) FROM titulo WHERE idTitulo = ?";
        Integer quantidade = connection.queryForObject(sql, Integer.class, idTitulo);
        return quantidade != null && quantidade > 0;
    }

    public void inserir(String author, String content, String rating, Integer idTitulo) {
        String sqlReview = "INSERT INTO review (author, content, rating, fkTitulo) VALUES (?, ?, ?, ?)";
        String sqlVerificar = "SELECT COUNT(*) FROM review WHERE author <=> ? AND content <=> ? AND rating <=> ? AND fkTitulo = ?";
        Integer quantidade = connection.queryForObject(sqlVerificar, Integer.class, author, content, rating, idTitulo);
        reviewsProcessadas++;

        if (Integer.valueOf(0).equals(quantidade)) {
            connection.update(sqlReview, author, content, rating, idTitulo);
            reviewsInseridas++;

            String msg = "Review inserida para o título: " + idTitulo;
            salvarLog(msg, "SUCESSO", "InserirReviewJDBC", 3);

            System.out.print("\r" + Main.getDataHora() + " [INFO] Reviews inseridas: " + reviewsInseridas);

        }
    }

    private void salvarLog(String msg, String statusLog, String source, int typeLog) {
        String sqlLog = "INSERT INTO log_Java (msg, statusLog, created_by, source, typeLog) VALUES (?, ?, ?, ?, ?)";
        connection.update(sqlLog, msg, statusLog, "sistema", source, typeLog);
        reviewsInseridas++;
    }

    public int getReviewsInseridas() {
        return reviewsInseridas;
    }

    public int getReviewsProcessadas() {
        return reviewsProcessadas;
    }
}
