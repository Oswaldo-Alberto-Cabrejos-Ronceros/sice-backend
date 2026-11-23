package pe.gob.dreica.sice.identidad.aplicacion;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.identidad.EventosIdentidad;
import pe.gob.dreica.sice.identidad.dominio.Permiso;
import pe.gob.dreica.sice.identidad.dominio.RepositorioPermisos;
import pe.gob.dreica.sice.identidad.dominio.RepositorioRoles;
import pe.gob.dreica.sice.identidad.dominio.Rol;

/** Roles extensibles: se crean y modifican en tiempo de ejecución, sin recompilar. */
@Service
public class ServicioRoles {

    private final RepositorioRoles roles;
    private final RepositorioPermisos permisos;
    private final ApplicationEventPublisher eventos;

    public ServicioRoles(RepositorioRoles roles, RepositorioPermisos permisos, ApplicationEventPublisher eventos) {
        this.roles = roles;
        this.permisos = permisos;
        this.eventos = eventos;
    }

    @Transactional(readOnly = true)
    public List<Rol> listar() {
        return roles.findAllByOrderByCodigo();
    }

    @Transactional(readOnly = true)
    public List<Permiso> permisos() {
        return permisos.findAllByOrderByModuloAscCodigoAsc();
    }

    @Transactional
    public Rol crear(String codigo, String nombre, String descripcion, Set<String> codigosPermiso) {
        if (roles.existsByCodigo(codigo)) {
            throw new ConflictoException("rol-duplicado", "Ya existe un rol con el código " + codigo + ".");
        }
        var rol = new Rol(codigo, nombre, descripcion);
        rol.reemplazarPermisos(resolverPermisos(codigosPermiso));
        roles.save(rol);
        publicar(rol, "CREADO");
        return rol;
    }

    @Transactional
    public Rol actualizar(UUID id, String nombre, String descripcion, Set<String> codigosPermiso) {
        Rol rol = roles.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Rol", id));
        rol.actualizar(nombre, descripcion);
        rol.reemplazarPermisos(resolverPermisos(codigosPermiso));
        publicar(rol, "MODIFICADO");
        return rol;
    }

    @Transactional
    public void eliminar(UUID id) {
        Rol rol = roles.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Rol", id));
        if (rol.isSistema()) {
            throw new ReglaNegocioException("rol-sistema", "Los roles del sistema no se pueden eliminar.");
        }
        publicar(rol, "ELIMINADO");
        roles.delete(rol);
    }

    private Set<Permiso> resolverPermisos(Set<String> codigos) {
        List<Permiso> encontrados = permisos.findAllById(codigos);
        if (encontrados.size() != codigos.size()) {
            throw new ReglaNegocioException("permiso-inexistente", "Uno o más permisos no existen.");
        }
        return new HashSet<>(encontrados);
    }

    private void publicar(Rol rol, String cambio) {
        var codigos = rol.getPermisos().stream().map(Permiso::getCodigo).sorted().toList();
        eventos.publishEvent(new EventosIdentidad.RolModificado(rol.getCodigo(), cambio, codigos,
                ContextoSeguridad.idActualONulo()));
    }
}
