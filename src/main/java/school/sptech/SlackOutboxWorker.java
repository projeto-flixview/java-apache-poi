package school.sptech;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class SlackOutboxWorker {

    private static final int INTERVALO_VERIFICACAO_SEGUNDOS = 5;
    private static final int TEMPO_LEASE_SEGUNDOS = 60;
    private static final int INTERVALO_RENOVACAO_SEGUNDOS = 30;

    private final JdbcTemplate connection;
    private final SlackNotifier slackNotifier;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "slack-outbox-worker");
        thread.setDaemon(false);
        return thread;
    });

    public SlackOutboxWorker(JdbcTemplate connection, SlackNotifier slackNotifier) {
        this.connection = connection;
        this.slackNotifier = slackNotifier;
    }

    public void start() {
        executor.scheduleWithFixedDelay(
                this::processarPendentes,
                0,
                INTERVALO_VERIFICACAO_SEGUNDOS,
                TimeUnit.SECONDS);
    }

    public void stop() {
        executor.shutdownNow();
    }

    void processarPendentes() {
        try {
            Long idNotificacao;
            while ((idNotificacao = buscarProximaNotificacao()) != null) {
                if (!reivindicarNotificacao(idNotificacao)) {
                    return;
                }

                Map<String, Object> registro = buscarNotificacao(idNotificacao);
                Titulos titulo = criarTitulo(registro);
                if (slackNotifier.notificarNovoTitulo(titulo)) {
                    marcarComoEnviada(idNotificacao);
                } else {
                    reagendar(idNotificacao);
                }
            }
        } catch (RuntimeException e) {
            System.err.println("[ERRO] Falha ao processar a fila Slack: " + e.getMessage());
        }
    }

    private Long buscarProximaNotificacao() {
        String sql = "SELECT id FROM notification_outbox "
                + "WHERE (status = 'PENDING' AND next_attempt_at <= CURRENT_TIMESTAMP) "
                + "OR (status = 'PROCESSING' AND locked_until <= CURRENT_TIMESTAMP) "
                + "ORDER BY id LIMIT 1";
        List<Long> ids = connection.queryForList(sql, Long.class);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private boolean reivindicarNotificacao(Long id) {
        String sql = "UPDATE notification_outbox "
                + "SET status = 'PROCESSING', attempt_count = attempt_count + 1, "
                + "locked_until = TIMESTAMPADD(SECOND, ?, CURRENT_TIMESTAMP), last_error = NULL "
                + "WHERE id = ? AND ((status = 'PENDING' AND next_attempt_at <= CURRENT_TIMESTAMP) "
                + "OR (status = 'PROCESSING' AND locked_until <= CURRENT_TIMESTAMP))";
        return connection.update(sql, TEMPO_LEASE_SEGUNDOS, id) == 1;
    }

    private Map<String, Object> buscarNotificacao(Long id) {
        String sql = "SELECT title_id, title, title_type, release_date "
                + "FROM notification_outbox WHERE id = ? AND status = 'PROCESSING'";
        return connection.queryForMap(sql, id);
    }

    private Titulos criarTitulo(Map<String, Object> registro) {
        Number id = (Number) registro.get("title_id");
        Object dataLancamento = registro.get("release_date");
        String data = dataLancamento == null ? null : dataLancamento.toString();
        return new Titulos(
                id.intValue(),
                (String) registro.get("title_type"),
                (String) registro.get("title"),
                null,
                null,
                data,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    private void marcarComoEnviada(Long id) {
        String sql = "UPDATE notification_outbox SET status = 'SENT', sent_at = CURRENT_TIMESTAMP, "
                + "locked_until = NULL, last_error = NULL WHERE id = ? AND status = 'PROCESSING'";
        if (connection.update(sql, id) != 1) {
            System.err.println("[ERRO] A mensagem Slack foi enviada, mas a fila não confirmou o ID " + id + ".");
        }
    }

    private void reagendar(Long id) {
        String sql = "UPDATE notification_outbox SET status = 'PENDING', "
                + "next_attempt_at = TIMESTAMPADD(SECOND, ?, CURRENT_TIMESTAMP), "
                + "locked_until = NULL, last_error = ? WHERE id = ? AND status = 'PROCESSING'";
        connection.update(sql, INTERVALO_RENOVACAO_SEGUNDOS,
                "Falha ou ausência de confirmação do Slack; consulte o log do worker.", id);
    }
}
