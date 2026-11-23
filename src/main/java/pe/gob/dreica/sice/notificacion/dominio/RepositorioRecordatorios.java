package pe.gob.dreica.sice.notificacion.dominio;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioRecordatorios extends JpaRepository<RecordatorioEnviado, UUID> {

    boolean existsByExpedienteIdAndEstadoAndVenceEnAndTipo(UUID expedienteId, String estado, Instant venceEn, String tipo);
}
