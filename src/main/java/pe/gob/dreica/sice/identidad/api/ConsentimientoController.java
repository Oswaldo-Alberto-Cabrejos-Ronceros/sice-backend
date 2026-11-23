package pe.gob.dreica.sice.identidad.api;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.identidad.aplicacion.ServicioConsentimiento;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.ConsentimientoDto;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.SolicitudConsentimiento;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.TextoConsentimientoDto;

@RestController
@Tag(name = "Consentimiento de datos personales")
class ConsentimientoController {

    private final ServicioConsentimiento servicio;
    private final IdentidadMapper mapper;

    ConsentimientoController(ServicioConsentimiento servicio, IdentidadMapper mapper) {
        this.servicio = servicio;
        this.mapper = mapper;
    }

    @GetMapping("/api/publico/consentimientos/{finalidad}")
    TextoConsentimientoDto texto(@PathVariable String finalidad) {
        var t = servicio.texto(finalidad);
        return new TextoConsentimientoDto(t.finalidad(), t.version(), t.titulo(), t.contenido());
    }

    @GetMapping("/api/consentimientos")
    List<ConsentimientoDto> propios() {
        return servicio.propios(ContextoSeguridad.actual().id()).stream().map(mapper::consentimiento).toList();
    }

    @PostMapping("/api/consentimientos")
    @ResponseStatus(HttpStatus.CREATED)
    ConsentimientoDto otorgar(@Valid @RequestBody SolicitudConsentimiento dto, HttpServletRequest request) {
        return mapper.consentimiento(servicio.otorgar(ContextoSeguridad.actual().id(), dto.finalidad(),
                dto.version(), request.getRemoteAddr()));
    }

    @DeleteMapping("/api/consentimientos/{id}")
    ConsentimientoDto revocar(@PathVariable UUID id) {
        return mapper.consentimiento(servicio.revocar(ContextoSeguridad.actual().id(), id));
    }
}
