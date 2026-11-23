package pe.gob.dreica.sice.identidad.aplicacion;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.identidad.EventosIdentidad;
import pe.gob.dreica.sice.identidad.dominio.RepositorioRoles;
import pe.gob.dreica.sice.identidad.dominio.RepositorioUsuarios;
import pe.gob.dreica.sice.identidad.dominio.Rol;
import pe.gob.dreica.sice.identidad.dominio.Usuario;

@Service
public class ServicioUsuarios {

    private final RepositorioUsuarios usuarios;
    private final RepositorioRoles roles;
    private final PasswordEncoder codificador;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;

    public ServicioUsuarios(RepositorioUsuarios usuarios, RepositorioRoles roles, PasswordEncoder codificador,
            ApplicationEventPublisher eventos, Clock reloj) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.codificador = codificador;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public Page<Usuario> buscar(String texto, Pageable pagina) {
        return usuarios.buscar(texto == null ? "" : texto.trim(), pagina);
    }

    @Transactional(readOnly = true)
    public Usuario obtener(UUID id) {
        return usuarios.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
    }

    @Transactional
    public Usuario crear(NuevoUsuario datos) {
        if (usuarios.existsByDni(datos.dni())) {
            throw new ConflictoException("dni-duplicado", "Ya existe un usuario con el DNI indicado.");
        }
        var usuario = new Usuario(datos.dni(), datos.nombres(), datos.apellidos(), datos.correo(), datos.celular(),
                codificador.encode(datos.contrasena()), datos.unidadOrganicaId(), reloj.instant());
        usuario.reemplazarRoles(resolverRoles(datos.roles()));
        usuarios.save(usuario);
        eventos.publishEvent(new EventosIdentidad.UsuarioCreado(usuario.getId(), List.copyOf(usuario.codigosRol()),
                ContextoSeguridad.idActualONulo()));
        return usuario;
    }

    @Transactional
    public Usuario asignarRoles(UUID id, Set<String> codigos) {
        Usuario usuario = obtener(id);
        usuario.reemplazarRoles(resolverRoles(codigos));
        eventos.publishEvent(new EventosIdentidad.UsuarioModificado(id, "ROLES",
                Map.of("roles", List.copyOf(usuario.codigosRol())), ContextoSeguridad.idActualONulo()));
        return usuario;
    }

    @Transactional
    public Usuario cambiarEstado(UUID id, boolean activo) {
        Usuario usuario = obtener(id);
        if (!activo && id.equals(ContextoSeguridad.idActualONulo())) {
            throw new ReglaNegocioException("autodesactivacion", "No puede desactivar su propia cuenta.");
        }
        usuario.cambiarEstado(activo);
        eventos.publishEvent(new EventosIdentidad.UsuarioModificado(id, "ESTADO", Map.of("activo", activo),
                ContextoSeguridad.idActualONulo()));
        return usuario;
    }

    private Set<Rol> resolverRoles(Set<String> codigos) {
        List<Rol> encontrados = roles.findByCodigoIn(codigos);
        if (encontrados.size() != codigos.size()) {
            throw new ReglaNegocioException("rol-inexistente", "Uno o más roles no existen.");
        }
        return new HashSet<>(encontrados);
    }

    public record NuevoUsuario(String dni, String nombres, String apellidos, String correo, String celular,
            String contrasena, UUID unidadOrganicaId, Set<String> roles) {
    }
}
