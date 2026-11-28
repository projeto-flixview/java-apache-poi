package school.sptech;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class SlackNotifier {

    private final String webhookUrl;
    private final HttpClient httpClient;
    private boolean webhookAusenteRegistrado;

    public SlackNotifier() {
        this(System.getenv("SLACK_WEBHOOK_URL"), HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build());
    }

    SlackNotifier(String webhookUrl, HttpClient httpClient) {
        this.webhookUrl = webhookUrl;
        this.httpClient = httpClient;
    }

    public boolean notificarNovoTitulo(Titulos titulo) {
        if (webhookUrl == null || webhookUrl.isBlank()) {
            if (!webhookAusenteRegistrado) {
                System.err.println("[AVISO] SLACK_WEBHOOK_URL não configurada; notificações Slack desativadas.");
                webhookAusenteRegistrado = true;
            }
            return false;
        }

        String mensagem = criarMensagem(titulo);
        HttpRequest requisicao;
        try {
            requisicao = HttpRequest.newBuilder(URI.create(webhookUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json; charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"text\":\"" + escaparJson(mensagem) + "\"}"))
                    .build();
        } catch (IllegalArgumentException e) {
            System.err.println("[ERRO] URL do webhook Slack inválida; verifique SLACK_WEBHOOK_URL.");
            return false;
        }

        try {
            HttpResponse<String> resposta = httpClient.send(requisicao, HttpResponse.BodyHandlers.ofString());
            if (resposta.statusCode() < 200 || resposta.statusCode() >= 300) {
                System.err.println("[ERRO] Falha na comunicação com Slack. HTTP " + resposta.statusCode() + ".");
                return false;
            }
            if (!"ok".equals(resposta.body().trim())) {
                System.err.println("[ERRO] Resposta inválida da API do Slack.");
                return false;
            }
            System.out.println("[INFO] Notificação enviada ao Slack para: " + titulo.getTitulo());
            return true;
        } catch (IOException e) {
            System.err.println("[ERRO] Falha na comunicação com Slack (" + e.getClass().getSimpleName() + ").");
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("[ERRO] Envio ao Slack interrompido.");
            return false;
        }
    }

    private String criarMensagem(Titulos titulo) {
        String tipo = titulo instanceof Filme ? "Filme"
                : titulo instanceof Serie ? "Série"
                : titulo.getTipo();
        String dataLancamento = titulo.getDtLancamento();
        if (dataLancamento == null || dataLancamento.isBlank()) {
            dataLancamento = "Não informada";
        } else if (dataLancamento.matches("\\d{4}-\\d{2}-\\d{2}")) {
            dataLancamento = dataLancamento.substring(0, 4);
        }

        return " Novo título adicionado ao FlixView!\n\n"
                + " Título: " + titulo.getTitulo() + "\n"
                + " Tipo: " + tipo + "\n"
                + " Data de lançamento: " + dataLancamento + "\n"
                + " Status: Inserido com sucesso no banco de dados.";
    }

    private String escaparJson(String valor) {
        StringBuilder resultado = new StringBuilder();
        for (int i = 0; i < valor.length(); i++) {
            char caractere = valor.charAt(i);
            switch (caractere) {
                case '"':
                    resultado.append("\\\"");
                    break;
                case '\\':
                    resultado.append("\\\\");
                    break;
                case '\b':
                    resultado.append("\\b");
                    break;
                case '\f':
                    resultado.append("\\f");
                    break;
                case '\n':
                    resultado.append("\\n");
                    break;
                case '\r':
                    resultado.append("\\r");
                    break;
                case '\t':
                    resultado.append("\\t");
                    break;
                default:
                    if (caractere < 0x20) {
                        resultado.append(String.format("\\u%04x", (int) caractere));
                    } else {
                        resultado.append(caractere);
                    }
            }
        }
        return resultado.toString();
    }
}
