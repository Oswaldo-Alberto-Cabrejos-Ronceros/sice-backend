package pe.gob.dreica.sice.nombramiento.api;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.nombramiento.aplicacion.ConsultasNombramiento;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioResoluciones;

@RestController
@RequestMapping("/api/nombramiento")
@Tag(name = "Nombramiento · Resoluciones")
class ResolucionesController {

    private final ServicioResoluciones servicio;
    private final ConsultasNombramiento consultas;

    ResolucionesController(ServicioResoluciones servicio, ConsultasNombramiento consultas) {
        this.servicio = servicio;
        this.consultas = consultas;
    }

    @GetMapping("/convocatorias/{id}/resoluciones")
    @PreAuthorize("hasAnyAuthority('NOMBRAMIENTO_RESOLUCION_PROYECTAR', 'NOMBRAMIENTO_RESOLUCION_FIRMAR')")
    List<ConsultasNombramiento.FilaResolucion> listar(@PathVariable UUID id) {
        return consultas.resoluciones(id);
    }

    @PostMapping("/adjudicaciones/{id}/resolucion")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_RESOLUCION_PROYECTAR')")
    void proyectar(@PathVariable UUID id) {
        servicio.proyectar(id, ContextoSeguridad.actual());
    }

    @PostMapping("/resoluciones/{id}/envio")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_RESOLUCION_PROYECTAR')")
    void enviar(@PathVariable UUID id) {
        servicio.enviarAFirma(id);
    }

    @PostMapping("/resoluciones/{id}/devolucion")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_RESOLUCION_FIRMAR')")
    void devolver(@PathVariable UUID id, @Valid @RequestBody Solicitudes.Motivo dto) {
        servicio.devolver(id, dto.motivo());
    }

    @PostMapping("/resoluciones/{id}/firma")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_RESOLUCION_FIRMAR')")
    void firmar(@PathVariable UUID id) {
        servicio.firmar(id, ContextoSeguridad.actual());
    }

    @PostMapping("/resoluciones/{id}/escalafon")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_ESCALAFON')")
    void escalafon(@PathVariable UUID id) {
        servicio.registrarEscalafon(id);
    }
}
