package pe.gob.dreica.sice.transparencia.aplicacion;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import pe.gob.dreica.sice.transparencia.ConjuntoDatos;

@Service
public class CatalogoDatosAbiertos {

    public static final String PUBLICADOR = "Dirección Regional de Educación de Ica";
    public static final String LICENCIA = "CC BY 4.0 (Creative Commons Atribución 4.0 Internacional)";

    private final ObjectProvider<ConjuntoDatos> conjuntos;

    public CatalogoDatosAbiertos(ObjectProvider<ConjuntoDatos> conjuntos) {
        this.conjuntos = conjuntos;
    }

    public List<ConjuntoDatos> listar() {
        return conjuntos.orderedStream().sorted(Comparator.comparing(ConjuntoDatos::tema).thenComparing(ConjuntoDatos::id)).toList();
    }

    public Optional<ConjuntoDatos> buscar(String id) {
        return listar().stream().filter(c -> c.id().equals(id)).findFirst();
    }
}
