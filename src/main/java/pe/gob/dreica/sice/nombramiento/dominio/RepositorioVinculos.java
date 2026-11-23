package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioVinculos extends JpaRepository<VinculoDeclarado, UUID> {
    List<VinculoDeclarado> findByMiembroIdOrderByDeclaradoEnDesc(UUID miembroId);
}
