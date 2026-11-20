package school.sptech;

import java.util.ArrayList;
import java.util.List;

public class Catalogo {
    private InfoCatalogo info;
    private List<Titulos> titulos;

    public Catalogo(String origem) {
        this.info = new InfoCatalogo(origem);
        this.titulos = new ArrayList<>();
    }

    public void adicionarTitulo(Titulos titulo) {
        if (titulo != null) {
            this.titulos.add(titulo);
        }
    }

    public InfoCatalogo getInfo() {
        return info;
    }

    public List<Titulos> getTitulos() {
        return titulos;
    }
}