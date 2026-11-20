package school.sptech;

import java.time.LocalDateTime;

public class InfoCatalogo {
    private String origem;
    private LocalDateTime dataGeracao;

    public InfoCatalogo(String origem) {
        this.origem = origem;
        this.dataGeracao = LocalDateTime.now();
    }

    public String getOrigem() {
        return origem;
    }

    public void setOrigem(String origem) {
        this.origem = origem;
    }

    public LocalDateTime getDataGeracao() {
        return dataGeracao;
    }
}