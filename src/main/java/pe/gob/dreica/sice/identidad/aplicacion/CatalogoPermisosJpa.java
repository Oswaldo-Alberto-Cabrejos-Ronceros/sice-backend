package pe.gob.dreica.sice.identidad.aplicacion;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.identidad.CatalogoPermisos;
import pe.gob.dreica.sice.identidad.dominio.Permiso;
import pe.gob.dreica.sice.identidad.dominio.RepositorioPermisos;

@Service
@Transactional(readOnly = true)
class CatalogoPermisosJpa implements CatalogoPermisos {

    private final RepositorioPermisos permisos;

    CatalogoPermisosJpa(RepositorioPermisos permisos) {
        this.permisos = permisos;
    }

    @Override
    public Set<String> inexistentes(Collection<String> codigos) {
        var faltantes = new HashSet<>(codigos);
        permisos.findAllById(codigos).stream().map(Permiso::getCodigo).forEach(faltantes::remove);
        return faltantes;
    }
}
