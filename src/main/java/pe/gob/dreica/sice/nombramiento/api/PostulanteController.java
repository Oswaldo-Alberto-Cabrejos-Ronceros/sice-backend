package pe.gob.dreica.sice.nombramiento.api;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.micrometer.core.instrument.MeterRegistry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.ObjectProvider;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.integracion.ServicioFirmaElectronica;
import pe.gob.dreica.sice.integracion.ServicioReniec;
import pe.gob.dreica.sice.nombramiento.aplicacion.ConsultasNombramiento;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioAdjudicacion;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioExpedienteDigital;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioFirmas;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioInscripcion;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioMeritos;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioResoluciones;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;

/** Acciones del docente postulante (y del operador en la adjudicación asistida). */
@RestController
@RequestMapping("/api/nombramiento")
@Tag(name = "Nombramiento · Postulante")
class PostulanteController {

    private final ServicioInscripcion inscripcion;
    private final ServicioFirmas firmas;
    private final ServicioExpedienteDigital expedienteDigital;
    private final ServicioMeritos meritos;
    private final ServicioAdjudicacion adjudicacion;
    private final ServicioResoluciones resoluciones;
    private final ConsultasNombramiento consultas;
    private final MeterRegistry metricas;

    PostulanteController(ServicioInscripcion inscripcion, ServicioFirmas firmas, ServicioExpedienteDigital expedienteDigital,
            ServicioMeritos meritos, ServicioAdjudicacion adjudicacion, ServicioResoluciones resoluciones,
            ConsultasNombramiento consultas, ObjectProvider<MeterRegistry> metricas) {
        this.inscripcion = inscripcion;
        this.firmas = firmas;
        this.expedienteDigital = expedienteDigital;
        this.meritos = meritos;
        this.adjudicacion = adjudicacion;
        this.resoluciones = resoluciones;
        this.consultas = consultas;
        this.metricas = metricas.getIfAvailable(() -> io.micrometer.core.instrument.Metrics.globalRegistry);
    }

    @GetMapping("/inscripcion/prellenado")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_POSTULAR')")
    @Operation(summary = "Datos de RENIEC del usuario (no editables)")
    ServicioReniec.PersonaReniec prellenado() {
        return inscripcion.prellenado(ContextoSeguridad.actual());
    }

    @GetMapping("/convocatorias/{id}/opciones")
    List<pe.gob.dreica.sice.nombramiento.aplicacion.ServicioInscripcion.Opcion> opciones(@PathVariable UUID id) {
        return inscripcion.opciones(id);
    }

    @PostMapping("/firmas/codigo")
    @Operation(summary = "Envía un código de firma al celular (simulado)")
    ServicioFirmaElectronica.SolicitudCodigo codigo(@Valid @RequestBody Solicitudes.SolicitudCodigo dto) {
        var actor = ContextoSeguridad.actual();
        String celular = dto.celular() != null ? dto.celular() : consultas.misPostulaciones(actor).stream().findFirst()
                .map(p -> consultas.detalle(p.id(), actor).datos().celular()).orElse(null);
        return firmas.solicitar(actor, dto.proposito(), celular);
    }

    @PostMapping("/convocatorias/{id}/postulaciones")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_POSTULAR')")
    ConsultasNombramiento.DetallePostulacion inscribir(@PathVariable UUID id, @Valid @RequestBody Solicitudes.Inscripcion dto) {
        var actor = ContextoSeguridad.actual();
        Postulacion p = inscripcion.inscribir(id, new ServicioInscripcion.Datos(dto.celular(), dto.correo(),
                dto.institucionFormacion(), dto.anioEgreso(), dto.especialidad().toUpperCase(), dto.nivel().toUpperCase(),
                dto.modalidad().toUpperCase(), dto.ugelId(), dto.tiposPlaza(), dto.discapacidad(), dto.licenciadoFfaa(),
                dto.codigoFirma()), actor);
        return consultas.detalle(p.getId(), actor);
    }

    @GetMapping("/postulaciones/mias")
    List<ConsultasNombramiento.ResumenPostulacion> mias() {
        return consultas.misPostulaciones(ContextoSeguridad.actual());
    }

    @GetMapping("/postulaciones/{id}")
    ConsultasNombramiento.DetallePostulacion detalle(@PathVariable UUID id) {
        return consultas.detalle(id, ContextoSeguridad.actual());
    }

    @PostMapping("/postulaciones/{id}/documentos-firmados")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_POSTULAR')")
    @Operation(summary = "Genera el FUT y las declaraciones juradas prellenados y los firma con el código")
    Map<String, String> firmarFut(@PathVariable UUID id, @Valid @RequestBody Solicitudes.CodigoFirma dto) {
        return expedienteDigital.firmarFutYDeclaraciones(id, dto.codigo(), ContextoSeguridad.actual());
    }

    @PostMapping("/postulaciones/{id}/reclamos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_POSTULAR')")
    void reclamar(@PathVariable UUID id, @Valid @RequestBody Solicitudes.NuevoReclamo dto) {
        meritos.presentarReclamo(id, dto.fundamento(), ContextoSeguridad.actual());
    }

    // ------------------------------------------------------------ sala de adjudicación

    @GetMapping("/postulaciones/{id}/plazas-elegibles")
    List<ServicioAdjudicacion.PlazaElegible> elegibles(@PathVariable UUID id) {
        return adjudicacion.plazasElegibles(id, ContextoSeguridad.actual());
    }

    @PostMapping("/postulaciones/{id}/reservas")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Reserva atómica de una plaza durante el turno")
    Map<String, Object> reservar(@PathVariable UUID id, @Valid @RequestBody Solicitudes.Reserva dto) {
        var muestra = io.micrometer.core.instrument.Timer.start(metricas);
        String resultado = "error";
        try {
            var r = adjudicacion.reservar(id, dto.plazaId(), ContextoSeguridad.actual());
            resultado = "reservada";
            return Map.of("reservaId", r.getId(), "expiraEn", r.getExpiraEn());
        } catch (pe.gob.dreica.sice.compartido.error.ConflictoException e) {
            resultado = "plaza-tomada";
            throw e;
        } catch (org.springframework.dao.PessimisticLockingFailureException e) {
            resultado = "plaza-ocupada";
            throw e;
        } finally {
            muestra.stop(io.micrometer.core.instrument.Timer.builder("sice.adjudicacion.reserva")
                    .description("Latencia de la reserva atómica de plaza en la sala de adjudicación")
                    .tag("resultado", resultado)
                    .publishPercentileHistogram()
                    .register(metricas));
        }
    }

    @PostMapping("/reservas/{id}/confirmacion")
    Map<String, Object> confirmar(@PathVariable UUID id) {
        var a = adjudicacion.confirmar(id, ContextoSeguridad.actual());
        return Map.of("adjudicacionId", a.getId());
    }

    @DeleteMapping("/reservas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void liberar(@PathVariable UUID id) {
        adjudicacion.liberar(id, ContextoSeguridad.actual());
    }

    @PostMapping("/postulaciones/{id}/sin-plaza")
    void sinPlaza(@PathVariable UUID id) {
        adjudicacion.terminarSinPlaza(id, ContextoSeguridad.actual());
    }

    @PostMapping("/adjudicaciones/{id}/acta/firma")
    @Operation(summary = "Firma del acta (E5): código del docente o conformidad presencial del operador")
    void firmarActa(@PathVariable UUID id, @Valid @RequestBody Solicitudes.FirmaActa dto) {
        adjudicacion.firmarActa(id, dto.codigo(), dto.conformidadPresencial(), ContextoSeguridad.actual());
    }

    @PostMapping("/postulaciones/{id}/toma-posesion")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_POSTULAR')")
    @Operation(summary = "Acta de toma de posesión (E6)")
    void tomarPosesion(@PathVariable UUID id, @Valid @RequestBody Solicitudes.TomaPosesion dto) {
        resoluciones.tomarPosesion(id, dto.fechaAsuncion(), dto.codigo(), ContextoSeguridad.actual());
    }
}
