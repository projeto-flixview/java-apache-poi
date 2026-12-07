
package school.sptech;

import org.springframework.jdbc.core.JdbcTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public class Main {

    private static JdbcTemplate logConnection;

    private static final HttpClient CLIENTE_HTTP = HttpClient.newHttpClient();

    public static void main(String[] args) {

        Path arquivo = null;
        Path arquivoReviews = null;
        int codigoSaida = 0;
        String eventKey = "poi-import-" + UUID.randomUUID();

        System.out.println("FLIXVIEW\n\n");

        try {

            log("[INFO] Iniciando conexão com o banco de dados...");
            DBConnectionProvider banco = new DBConnectionProvider();

            JdbcTemplate connection = banco.getConnection();
            logConnection = connection;

            InserirTituloJDBC jdbc = banco.getInserirTitulo();
            InserirReviewJDBC jdbcReview = new InserirReviewJDBC(connection);

            log("[INFO] Baixando catálogo do S3...");
            S3Provider s3Provider = new S3Provider();

            arquivo = s3Provider.baixarArquivo(
                    "s3-flixview-bd",
                    "flixview_catalogo_completo.xlsx"
            );

            log("[INFO] Download do catálogo finalizado.");

            log("[INFO] Iniciando importação do catálogo de Filmes...");
//            LerFilmes.ler(jdbc, arquivo);
            System.out.println();
            log("[INFO] Importação do catálogo de Filmes finalizada.");

            log("[INFO] Iniciando importação do catálogo de Séries...");
//            LerSeries.ler(jdbc, arquivo);
            System.out.println();
            log("[INFO] Importação do catálogo de Séries finalizada.");

            log("[INFO] Baixando arquivo de reviews do S3...");

            arquivoReviews = s3Provider.baixarArquivo(
                    "s3-flixview-bd",
                    "flixview_reviews.xlsx"
            );

            log("[INFO] Download das reviews finalizado.");

            log("[INFO] Iniciando importação das reviews...");
            LerReviews.ler(jdbcReview, arquivoReviews);
            System.out.println();
            log("[INFO] Importação das reviews finalizada.");

            log("[INFO] Processo finalizado com sucesso!");

            try {

                enviarEvento(
                        "PROCESSAMENTO_CONCLUIDO",
                        eventKey,
                        "\"dataHora\":\"" + escaparJson(LocalDateTime.now().toString()) + "\","
                                + "\"resultado\":\"Concluído com sucesso\","
                                + "\"inseridos\":" + (jdbc.getFilmesInseridos() + jdbc.getSeriesInseridas()) + ","
                                + "\"atualizados\":0,"
                                + "\"processados\":" + jdbc.getTitulosProcessados() + ","
                                + "\"reviewsInseridas\":" + jdbcReview.getReviewsInseridas() + ","
                                + "\"reviewsProcessadas\":" + jdbcReview.getReviewsProcessadas() + ","
                );

            } catch (Exception erroEvento) {

                codigoSaida = 2;

                logErro("[ERRO] Importação concluída, mas não foi possível enviar a notificação.");
                erroEvento.printStackTrace();
            }

        } catch (Exception e) {

            codigoSaida = 1;

            try {
                logErro("[ERRO] Falha na importação do catálogo e das reviews. Operação finalizada!");
            } catch (Exception erroLog) {
                System.err.println("[ERRO] Não foi possível registrar o erro no banco.");
            }

            e.printStackTrace();

            try {

                enviarEvento(
                        "FALHA_PROCESSAMENTO",
                        eventKey,
                        "\"dataHora\":\"" + escaparJson(LocalDateTime.now().toString()) + "\","
                                + "\"etapa\":\"Importação do catálogo e das reviews\","
                                + "\"erro\":\"" + escaparJson(e.getMessage()) + "\","
                                + "\"situacao\":\"Falha na importação\""
                );

            } catch (Exception erroEvento) {
                System.err.println("[ERRO] Não foi possível notificar a falha à API.");
                erroEvento.printStackTrace();
            }
        } finally {

            if (arquivo != null) {
                try {
                    Files.deleteIfExists(arquivo);
                    log("[INFO] Arquivo temporário do catálogo removido.");
                } catch (Exception e) {
                    System.err.println("[ERRO] Não foi possível remover o arquivo temporário: " + e.getMessage());
                }
            }

            if (arquivoReviews != null) {
                try {
                    Files.deleteIfExists(arquivoReviews);
                    log("[INFO] Arquivo temporário das reviews removido.");
                } catch (Exception e) {
                    System.err.println("[ERRO] Não foi possível remover o arquivo temporário das reviews: " + e.getMessage());
                }
            }
        }

        if (codigoSaida != 0) {
            System.exit(codigoSaida);
        }
    }

    private static void enviarEvento(String tipo, String eventKey, String dados)
            throws Exception {

        String url = System.getenv("FLIXVIEW_NOTIFICATION_EVENT_URL");
        String secret = System.getenv("FLIXVIEW_NOTIFICATION_EVENT_SECRET");

        if (url == null || url.isBlank()
                || secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "Configure FLIXVIEW_NOTIFICATION_EVENT_URL e FLIXVIEW_NOTIFICATION_EVENT_SECRET."
            );
        }

        String corpo = "{"
                + "\"tipo\":\"" + tipo + "\","
                + "\"eventKey\":\"" + eventKey + "\","
                + dados
                + "}";

        Exception ultimoErro = null;

        for (int tentativa = 1; tentativa <= 3; tentativa++) {

            try {

                HttpRequest requisicao = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .header("X-FlixView-Event-Secret", secret)
                        .POST(HttpRequest.BodyPublishers.ofString(corpo))
                        .build();

                HttpResponse<String> resposta = CLIENTE_HTTP.send(
                        requisicao,
                        HttpResponse.BodyHandlers.ofString()
                );

                if (resposta.statusCode() < 200 || resposta.statusCode() >= 300) {
                    throw new IllegalStateException(
                            "API retornou status HTTP " + resposta.statusCode()
                    );
                }

                System.out.println("[INFO] Evento " + tipo + " enviado para a API.");
                return;

            } catch (Exception e) {

                ultimoErro = e;

                System.err.println(
                        "[AVISO] Tentativa " + tentativa
                                + " de envio do evento " + tipo + " falhou: "
                                + e.getMessage()
                );

                if (tentativa < 3) {
                    try {
                        Thread.sleep(tentativa * 2000L);
                    } catch (InterruptedException erroInterrupcao) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(
                                "Envio do evento interrompido.",
                                erroInterrupcao
                        );
                    }
                }
            }
        }

        throw new IllegalStateException(
                "Não foi possível enviar o evento " + tipo + " após 3 tentativas.",
                ultimoErro
        );
    }

    private static String escaparJson(String valor) {

        if (valor == null) {
            return "";
        }

        return valor
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    public static void log(String mensagem) {
        if (!mensagem.isBlank()) {
            System.out.println(getDataHora() + " " + mensagem);
            registrarLog(mensagem, "SUCESSO", "Main", 5);
        }
    }

    public static void logErro(String mensagem) {
        System.err.println(getDataHora() + " " + mensagem);
        registrarLog(mensagem, "FALHA", "Main", 4);
    }

    public static void logErro(String source, int typeLog, String mensagem) {
        System.err.println(getDataHora() + " " + mensagem);
        registrarLog(mensagem, "FALHA", source, typeLog);
    }

    private static void registrarLog(String msg, String statusLog, String source, int typeLog) {
        if (logConnection != null) {
            String sql = "INSERT INTO log_Java (msg, statusLog, created_by, source, typeLog) VALUES (?, ?, ?, ?, ?)";
            logConnection.update(sql, msg, statusLog, "sistema", source, typeLog);
        }
    }

    public static String getDataHora() {
        LocalDateTime dtAv = LocalDateTime.now();
        DateTimeFormatter formatado = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy");
        return dtAv.format(formatado);
    }
}
