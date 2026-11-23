package pe.gob.dreica.sice.nombramiento.dominio;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioObservaciones extends JpaRepository<ObservacionDocumento, UUID> {
    List<ObservacionDocumento> findByPostulacionIdOrderByCreadaEn(UUID postulacionId);

    List<ObservacionDocumento> findByPostulacionIdAndEstado(UUID postulacionId, ObservacionDocumento.Estado estado);

    List<ObservacionDocumento> findByEstadoAndPlazoHastaBefore(ObservacionDocumento.Estado estado, Instant limite);
}
