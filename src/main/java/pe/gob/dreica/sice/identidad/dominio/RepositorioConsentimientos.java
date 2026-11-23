package pe.gob.dreica.sice.identidad.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioConsentimientos extends JpaRepository<Consentimiento, UUID> {

    List<Consentimiento> findByUsuarioIdOrderByOtorgadoEnDesc(UUID usuarioId);

    Optional<Consentimiento> findFirstByUsuarioIdAndFinalidadAndRevocadoEnIsNull(UUID usuarioId, String finalidad);
}
