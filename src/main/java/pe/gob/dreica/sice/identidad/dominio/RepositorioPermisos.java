package pe.gob.dreica.sice.identidad.dominio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioPermisos extends JpaRepository<Permiso, String> {

    List<Permiso> findAllByOrderByModuloAscCodigoAsc();
}
