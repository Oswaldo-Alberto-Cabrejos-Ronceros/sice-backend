package pe.gob.dreica.sice.tramite.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RepositorioTiposTramite extends JpaRepository<TipoTramite, UUID> {

    Optional<TipoTramite> findFirstByCodigoAndActivoTrue(String codigo);

    List<TipoTramite> findByActivoTrueOrderByNombre();

    List<TipoTramite> findAllByOrderByCodigoAscVersionDesc();

    @Query("select coalesce(max(t.version), 0) from TipoTramite t where t.codigo = :codigo")
    int ultimaVersion(String codigo);
}
