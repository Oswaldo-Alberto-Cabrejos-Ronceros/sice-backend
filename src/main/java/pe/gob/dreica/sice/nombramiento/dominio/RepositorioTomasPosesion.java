package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioTomasPosesion extends JpaRepository<TomaPosesion, UUID> {
    Optional<TomaPosesion> findByResolucionId(UUID resolucionId);
}
