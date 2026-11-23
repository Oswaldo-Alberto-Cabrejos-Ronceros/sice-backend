package pe.gob.dreica.sice.identidad.api;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.identidad.aplicacion.ServicioRoles;
import pe.gob.dreica.sice.identidad.aplicacion.ServicioUsuarios;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.CambioEstado;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.NuevoUsuarioDto;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.PermisoDto;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.RolDto;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.RolEntrada;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.RolesUsuario;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.UsuarioDto;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Administración de identidad")
class AdministracionIdentidadController {

    private final ServicioUsuarios usuarios;
    private final ServicioRoles roles;
    private final IdentidadMapper mapper;

    AdministracionIdentidadController(ServicioUsuarios usuarios, ServicioRoles roles, IdentidadMapper mapper) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.mapper = mapper;
    }

    @GetMapping("/usuarios")
    @PreAuthorize("hasAuthority('USUARIO_ADMINISTRAR')")
    Page<UsuarioDto> usuarios(@RequestParam(required = false) String texto,
            @PageableDefault(size = 20, sort = "apellidos") Pageable pagina) {
        return usuarios.buscar(texto, pagina).map(mapper::usuario);
    }

    @PostMapping("/usuarios")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('USUARIO_ADMINISTRAR')")
    @Operation(summary = "Crea un usuario interno (personal de la DRE o UGEL)")
    UsuarioDto crearUsuario(@Valid @RequestBody NuevoUsuarioDto dto) {
        return mapper.usuario(usuarios.crear(new ServicioUsuarios.NuevoUsuario(dto.dni(), dto.nombres(),
                dto.apellidos(), dto.correo(), dto.celular(), dto.contrasena(), dto.unidadOrganicaId(), dto.roles())));
    }

    @PutMapping("/usuarios/{id}/roles")
    @PreAuthorize("hasAuthority('USUARIO_ADMINISTRAR')")
    UsuarioDto asignarRoles(@PathVariable UUID id, @Valid @RequestBody RolesUsuario dto) {
        return mapper.usuario(usuarios.asignarRoles(id, dto.roles()));
    }

    @PatchMapping("/usuarios/{id}/estado")
    @PreAuthorize("hasAuthority('USUARIO_ADMINISTRAR')")
    UsuarioDto cambiarEstado(@PathVariable UUID id, @Valid @RequestBody CambioEstado dto) {
        return mapper.usuario(usuarios.cambiarEstado(id, dto.activo()));
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAnyAuthority('ROL_ADMINISTRAR', 'USUARIO_ADMINISTRAR')")
    List<RolDto> roles() {
        return roles.listar().stream().map(mapper::rol).toList();
    }

    @GetMapping("/permisos")
    @PreAuthorize("hasAuthority('ROL_ADMINISTRAR')")
    List<PermisoDto> permisos() {
        return roles.permisos().stream().map(mapper::permiso).toList();
    }

    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ROL_ADMINISTRAR')")
    RolDto crearRol(@Valid @RequestBody RolEntrada dto) {
        return mapper.rol(roles.crear(dto.codigo(), dto.nombre(), dto.descripcion(), dto.permisos()));
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('ROL_ADMINISTRAR')")
    RolDto actualizarRol(@PathVariable UUID id, @Valid @RequestBody RolEntrada dto) {
        return mapper.rol(roles.actualizar(id, dto.nombre(), dto.descripcion(), dto.permisos()));
    }

    @DeleteMapping("/roles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('ROL_ADMINISTRAR')")
    void eliminarRol(@PathVariable UUID id) {
        roles.eliminar(id);
    }
}
