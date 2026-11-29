package school.sptech;

import org.springframework.jdbc.core.JdbcTemplate;
import software.amazon.awssdk.services.s3.S3Client;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Main {

    private static JdbcTemplate logConnection;

    public static void main(String[] args) {

        S3Client s3Client = new S3Provider().getS3Client();
        String bucketName = "s3-flixview-bd";

        System.out.println("FLIXVIEW\n\n");

        try {

            log("[INFO] Iniciando conexão com o banco de dados...");
            DBConnectionProvider banco = new DBConnectionProvider();

            JdbcTemplate connection = banco.getConnection();
            logConnection = connection;

            SlackOutboxWorker outboxWorker = new SlackOutboxWorker(connection, new SlackNotifier());
            outboxWorker.start();
            Runtime.getRuntime().addShutdownHook(new Thread(outboxWorker::stop, "slack-outbox-shutdown"));
            log("[INFO] Monitor da fila de notificações Slack iniciado.");

            InserirTituloJDBC jdbc = new InserirTituloJDBC(connection);

            log("[INFO] Iniciando importação do catálogo de Filmes...");
            LerFilmes.ler(jdbc);
            System.out.println();
            log("[INFO] Importação do catálogo de Filmes finalizada.");

            log("[INFO] Iniciando importação do catálogo de Séries...");
            LerSeries.ler(jdbc);
            System.out.println();
            log("[INFO] Importação do catálogo de Séries finalizada.");

            log("[INFO] Processo finalizado com sucesso!");
        } catch (Exception e) {
            logErro("[ERRO] Falha na importação do catálogo. Operação Finalizada!");
            e.printStackTrace();
            System.exit(1);
        }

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