package pe.gob.dreica.sice.organizacion.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioUnidades extends JpaRepository<UnidadOrganica, UUID> {

    Optional<UnidadOrganica> findByCodigo(String codigo);

    List<UnidadOrganica> findByActivaTrueOrderByCodigo();
}
