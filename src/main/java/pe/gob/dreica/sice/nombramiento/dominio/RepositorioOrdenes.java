package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioOrdenes extends JpaRepository<OrdenMerito, UUID> {
    List<OrdenMerito> findByCuadroIdOrderByPuesto(UUID cuadroId);

    Optional<OrdenMerito> findByCuadroIdAndPostulacionId(UUID cuadroId, UUID postulacionId);
}
