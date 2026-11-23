package pe.gob.dreica.sice.tramite.dominio;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioCargos extends JpaRepository<CargoElectronico, UUID> {

    List<CargoElectronico> findByExpedienteIdOrderByEmitidoEnAsc(UUID expedienteId);
}
