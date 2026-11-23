package pe.gob.dreica.sice.tramite.dominio;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioMovimientos extends JpaRepository<Movimiento, UUID> {

    List<Movimiento> findByExpedienteIdOrderByOcurridoEnAsc(UUID expedienteId);
}
