package school.sptech;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlackOutboxWorkerTest {

    private HttpServer server;
    private AtomicInteger requisicoes;
    private AtomicInteger statusResposta;
    private AtomicReference<String> mensagem;
    private JdbcTemplate banco;

    @BeforeEach
    void iniciarDependencias() throws IOException {
        requisicoes = new AtomicInteger();
        statusResposta = new AtomicInteger(200);
        mensagem = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/webhook", exchange -> {
            requisicoes.incrementAndGet();
            mensagem.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            int status = statusResposta.get();
            byte[] resposta = (status == 200 ? "ok" : "erro").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, resposta.length);
            exchange.getResponseBody().write(resposta);
            exchange.close();
        });
        server.start();

        String databaseName = "outbox_" + UUID.randomUUID().toString().replace("-", "");
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + databaseName + ";MODE=MySQL;DB_CLOSE_DELAY=-1",
                "sa",
                "");
        banco = new JdbcTemplate(dataSource);
        banco.execute("CREATE TABLE notification_outbox ("
                + "id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                + "title_id INT NOT NULL, "
                + "title VARCHAR(200) NOT NULL, "
                + "title_type VARCHAR(20) NOT NULL, "
                + "release_date DATE, "
                + "status VARCHAR(16) NOT NULL DEFAULT 'PENDING', "
                + "attempt_count INT NOT NULL DEFAULT 0, "
                + "next_attempt_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                + "locked_until TIMESTAMP NULL, "
                + "last_error CLOB NULL, "
                + "sent_at TIMESTAMP NULL)");
    }

    @AfterEach
    void pararServidorSlack() {
        server.stop(0);
    }

    @Test
    void marcaComoEnviadaEnaoReenviaQuandoWorkerExecutaNovamente() {
        inserirNotificacao(17, "Filme de teste", "Filme");
        SlackOutboxWorker worker = criarWorker();

        worker.processarPendentes();
        worker.processarPendentes();

        assertEquals(1, requisicoes.get());
        assertEquals("SENT", statusDaNotificacao());
        assertEquals(1, tentativasDaNotificacao());
        assertNotNull(banco.queryForObject(
                "SELECT sent_at FROM notification_outbox WHERE title_id = 17", java.sql.Timestamp.class));
        assertTrue(mensagem.get().contains("Filme"));
    }

    @Test
    void enviaSerieEconfirmaEstadoEnviado() {
        inserirNotificacao(18, "Série de teste", "Série");

        criarWorker().processarPendentes();

        assertEquals(1, requisicoes.get());
        assertEquals("SENT", statusDaNotificacao());
        assertTrue(mensagem.get().contains("Série"));
    }

    @Test
    void mantemPendenteParaNovaTentativaQuandoSlackFalha() {
        statusResposta.set(503);
        inserirNotificacao(19, "Falha temporária", "Filme");

        criarWorker().processarPendentes();

        assertEquals(1, requisicoes.get());
        assertEquals("PENDING", statusDaNotificacao());
        assertEquals(1, tentativasDaNotificacao());
        assertNotNull(banco.queryForObject(
                "SELECT last_error FROM notification_outbox WHERE title_id = 19", String.class));
    }

    private SlackOutboxWorker criarWorker() {
        String webhook = "http://127.0.0.1:" + server.getAddress().getPort() + "/webhook";
        return new SlackOutboxWorker(banco,
                new SlackNotifier(webhook, HttpClient.newHttpClient()));
    }

    private void inserirNotificacao(int titleId, String title, String type) {
        banco.update("INSERT INTO notification_outbox (title_id, title, title_type, release_date) "
                        + "VALUES (?, ?, ?, ?)",
                titleId, title, type, java.sql.Date.valueOf("2020-01-02"));
    }

    private String statusDaNotificacao() {
        return banco.queryForObject("SELECT status FROM notification_outbox", String.class);
    }

    private Integer tentativasDaNotificacao() {
        return banco.queryForObject("SELECT attempt_count FROM notification_outbox", Integer.class);
    }
}
