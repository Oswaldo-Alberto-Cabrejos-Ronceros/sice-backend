package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioCuadros extends JpaRepository<CuadroMeritos, UUID> {
    Optional<CuadroMeritos> findFirstByConvocatoriaIdAndTipoOrderByPublicadoEnDesc(UUID convocatoriaId, CuadroMeritos.Tipo tipo);
}
