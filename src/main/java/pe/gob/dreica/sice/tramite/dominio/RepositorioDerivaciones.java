package pe.gob.dreica.sice.tramite.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioDerivaciones extends JpaRepository<Derivacion, UUID> {

    List<Derivacion> findByExpedienteIdOrderByDerivadoEnAsc(UUID expedienteId);

    Optional<Derivacion> findFirstByExpedienteIdAndRecibidoEnIsNull(UUID expedienteId);
}
