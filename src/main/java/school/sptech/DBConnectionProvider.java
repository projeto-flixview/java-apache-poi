package school.sptech;

import org.apache.commons.dbcp2.BasicDataSource;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

public class DBConnectionProvider {

    private final DataSource dataSource;
    private final InserirTituloJDBC inserirTitulo;

    public DBConnectionProvider() {
        BasicDataSource basicDataSource = new BasicDataSource();
        basicDataSource.setDriverClassName("com.mysql.cj.jdbc.Driver");
        basicDataSource.setUrl(System.getenv().getOrDefault("DB_URL", "jdbc:mysql://localhost:3306/flixview"));
        basicDataSource.setUsername(obterVariavelObrigatoria("DB_USER"));
        basicDataSource.setPassword(obterVariavelObrigatoria("DB_PASSWORD"));

        this.dataSource = basicDataSource;

        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        this.inserirTitulo = new InserirTituloJDBC(jdbcTemplate);
    }

    private String obterVariavelObrigatoria(String nome) {
        String valor = System.getenv(nome);
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException("Configure a variável de ambiente " + nome + ".");
        }
        return valor;
    }

    public JdbcTemplate getConnection() {
        return new JdbcTemplate(dataSource);
    }

    public InserirTituloJDBC getInserirTitulo() {
        return inserirTitulo;
    }
}