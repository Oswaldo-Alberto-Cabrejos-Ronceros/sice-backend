package pe.gob.dreica.sice.organizacion;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DirectorioUnidades {

    Optional<UnidadResumen> porId(UUID id);

    Optional<UnidadResumen> porCodigo(String codigo);

    List<UnidadResumen> todas();

    record UnidadResumen(UUID id, String codigo, String nombre, String tipo, UUID padreId) {
    }
}
