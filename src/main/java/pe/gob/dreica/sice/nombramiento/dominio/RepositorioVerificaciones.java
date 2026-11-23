package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioVerificaciones extends JpaRepository<VerificacionDocumento, UUID> {
    List<VerificacionDocumento> findByPostulacionIdOrderByVerificadoEnDesc(UUID postulacionId);
}
