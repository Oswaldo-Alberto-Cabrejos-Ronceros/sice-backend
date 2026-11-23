package pe.gob.dreica.sice.identidad.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioRoles extends JpaRepository<Rol, UUID> {

    Optional<Rol> findByCodigo(String codigo);

    List<Rol> findByCodigoIn(Collection<String> codigos);

    boolean existsByCodigo(String codigo);

    List<Rol> findAllByOrderByCodigo();
}
