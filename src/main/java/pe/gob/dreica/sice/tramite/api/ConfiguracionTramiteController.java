package pe.gob.dreica.sice.tramite.api;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.tramite.aplicacion.Permisos;
import pe.gob.dreica.sice.tramite.aplicacion.ServicioConfiguracion;
import pe.gob.dreica.sice.tramite.api.DtosTramite.DefinicionDto;
import pe.gob.dreica.sice.tramite.api.DtosTramite.TipoTramiteDetalle;
import pe.gob.dreica.sice.tramite.api.DtosTramite.TipoTramiteResumen;

@RestController
@Tag(name = "Configuración de trámites")
class ConfiguracionTramiteController {

    private final ServicioConfiguracion servicio;
    private final TramiteMapper mapper;

    ConfiguracionTramiteController(ServicioConfiguracion servicio, TramiteMapper mapper) {
        this.servicio = servicio;
        this.mapper = mapper;
    }

    @GetMapping("/api/tramites/iniciables")
    @PreAuthorize("hasAuthority('EXPEDIENTE_CREAR')")
    @Operation(summary = "Tipos de trámite que el usuario puede iniciar")
    List<TipoTramiteResumen> iniciables() {
        boolean personal = ContextoSeguridad.actual().tienePermiso(Permisos.EXPEDIENTE_VER_TODOS);
        return servicio.activos().stream()
                .filter(t -> personal || t.isPermiteInicioCiudadano())
                .map(mapper::resumen)
                .toList();
    }

    @GetMapping("/api/admin/tramites")
    @PreAuthorize("hasAuthority('TRAMITE_CONFIGURAR')")
    List<TipoTramiteResumen> listar() {
        return servicio.listar().stream().map(mapper::resumen).toList();
    }

    @GetMapping("/api/admin/tramites/{id}")
    @PreAuthorize("hasAuthority('TRAMITE_CONFIGURAR')")
    TipoTramiteDetalle detalle(@PathVariable UUID id) {
        return mapper.detalle(servicio.obtener(id));
    }

    @PostMapping("/api/admin/tramites/validacion")
    @PreAuthorize("hasAuthority('TRAMITE_CONFIGURAR')")
    @Operation(summary = "Valida una definición de flujo sin guardarla")
    List<String> validar(@Valid @RequestBody DefinicionDto dto) {
        return servicio.validar(mapper.definicion(dto));
    }

    @PostMapping("/api/admin/tramites")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('TRAMITE_CONFIGURAR')")
    @Operation(summary = "Registra un tipo de trámite (o una nueva versión si el código ya existe)")
    TipoTramiteDetalle registrar(@Valid @RequestBody DefinicionDto dto) {
        return mapper.detalle(servicio.obtener(servicio.registrar(mapper.definicion(dto)).getId()));
    }
}
