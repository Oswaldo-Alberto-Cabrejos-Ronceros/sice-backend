package pe.gob.dreica.sice.nombramiento.api;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.nombramiento.aplicacion.ConsultasNombramiento;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioAdjudicacion;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioConvocatorias;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioEvaluacion;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioExamen;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioMeritos;
import pe.gob.dreica.sice.nombramiento.dominio.CuadroMeritos;

/** Operaciones del Comité: convocatoria, examen, verificación, méritos, reclamos y conducción de la adjudicación. */
@RestController
@RequestMapping("/api/nombramiento")
@Tag(name = "Nombramiento · Comité")
class GestionController {

    private final ServicioConvocatorias convocatorias;
    private final ServicioExamen examen;
    private final ServicioEvaluacion evaluacion;
    private final ServicioMeritos meritos;
    private final ServicioAdjudicacion adjudicacion;
    private final ConsultasNombramiento consultas;

    GestionController(ServicioConvocatorias convocatorias, ServicioExamen examen, ServicioEvaluacion evaluacion,
            ServicioMeritos meritos, ServicioAdjudicacion adjudicacion, ConsultasNombramiento consultas) {
        this.convocatorias = convocatorias;
        this.examen = examen;
        this.evaluacion = evaluacion;
        this.meritos = meritos;
        this.adjudicacion = adjudicacion;
        this.consultas = consultas;
    }

    // ------------------------------------------------------------ convocatoria

    @GetMapping("/convocatorias")
    List<Vistas.ConvocatoriaDto> convocatorias() {
        return convocatorias.listar().stream().map(Vistas.ConvocatoriaDto::de).toList();
    }

    @GetMapping("/convocatorias/{id}")
    Vistas.ConvocatoriaDetalle convocatoria(@PathVariable UUID id) {
        var c = convocatorias.listar().stream().filter(x -> x.getId().equals(id)).findFirst()
                .orElseThrow(() -> new pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException("Convocatoria", id));
        return new Vistas.ConvocatoriaDetalle(Vistas.ConvocatoriaDto.de(c), Vistas.ParametrosDto.de(c), convocatorias.resumen(id));
    }

    @PostMapping("/convocatorias")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_GESTIONAR')")
    Vistas.ConvocatoriaDto crear(@Valid @RequestBody Solicitudes.NuevaConvocatoria dto) {
        return Vistas.ConvocatoriaDto.de(convocatorias.crear(dto.codigo(), dto.nombre(), dto.anio(), dto.parametros().dominio()));
    }

    @PutMapping("/convocatorias/{id}/parametros")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_GESTIONAR')")
    Vistas.ConvocatoriaDto parametros(@PathVariable UUID id, @Valid @RequestBody Solicitudes.Parametros dto) {
        return Vistas.ConvocatoriaDto.de(convocatorias.actualizarParametros(id, dto.dominio()));
    }

    @PostMapping("/convocatorias/{id}/fase")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_GESTIONAR')")
    @Operation(summary = "Cierra inscripciones (EXAMEN) o cierra la convocatoria (CERRADA)")
    Vistas.ConvocatoriaDto fase(@PathVariable UUID id, @Valid @RequestBody Solicitudes.CambioFase dto) {
        return Vistas.ConvocatoriaDto.de(convocatorias.avanzarFase(id, dto.fase()));
    }

    @PostMapping(path = "/instituciones/importacion", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_GESTIONAR')")
    ServicioConvocatorias.ResultadoImportacion importarInstituciones(@RequestPart("archivo") MultipartFile archivo) throws IOException {
        return convocatorias.importarInstituciones(archivo.getBytes());
    }

    // ------------------------------------------------------------ examen

    @GetMapping("/examen/{codigoExpediente}")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_RESULTADOS')")
    @Operation(summary = "Datos del postulante al escanear el QR de su constancia")
    Vistas.Asistencia asistencia(@PathVariable String codigoExpediente) {
        return Vistas.Asistencia.de(examen.porCodigo(codigoExpediente));
    }

    @PostMapping("/examen/{codigoExpediente}/asistencia")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_RESULTADOS')")
    Vistas.Asistencia registrarAsistencia(@PathVariable String codigoExpediente) {
        return Vistas.Asistencia.de(examen.registrarAsistencia(codigoExpediente));
    }

    @PostMapping(path = "/convocatorias/{id}/resultados", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_RESULTADOS')")
    @Operation(summary = "Carga resultados (CSV dni,puntaje). confirmar=false solo valida")
    ServicioExamen.CargaResultados resultados(@PathVariable UUID id, @RequestPart("archivo") MultipartFile archivo,
            @RequestParam(defaultValue = "false") boolean confirmar) throws IOException {
        return examen.cargarResultados(id, archivo.getBytes(), confirmar);
    }

    @PostMapping("/convocatorias/{id}/resultados/publicacion")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_RESULTADOS')")
    Map<String, Long> publicarResultados(@PathVariable UUID id) {
        return examen.publicarResultados(id);
    }

    // ------------------------------------------------------------ verificación

    @GetMapping("/convocatorias/{id}/verificacion")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_VERIFICAR')")
    List<ServicioEvaluacion.FilaBandeja> bandeja(@PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean soloExcepciones) {
        return evaluacion.bandeja(id, soloExcepciones);
    }

    @GetMapping("/postulaciones/{id}/verificacion")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_VERIFICAR')")
    ConsultasNombramiento.VerificacionVista verificacion(@PathVariable UUID id) {
        return consultas.verificacion(id);
    }

    @PostMapping("/alertas/{id}/decision")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_VERIFICAR')")
    void decidirAlerta(@PathVariable UUID id, @Valid @RequestBody Solicitudes.DecisionAlerta dto) {
        evaluacion.decidirAlerta(id, dto.confirmar(), dto.motivo(), ContextoSeguridad.actual());
    }

    @PostMapping("/postulaciones/{id}/observaciones")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_VERIFICAR')")
    void agregarObservacion(@PathVariable UUID id, @Valid @RequestBody Solicitudes.NuevaObservacion dto) {
        evaluacion.agregarObservacion(id, dto.requisito(), dto.descripcion(), ContextoSeguridad.actual());
    }

    @DeleteMapping("/observaciones/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_VERIFICAR')")
    void eliminarObservacion(@PathVariable UUID id) {
        evaluacion.eliminarObservacion(id);
    }

    @PostMapping("/postulaciones/{id}/observacion")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_VERIFICAR')")
    @Operation(summary = "Notifica las observaciones en borrador con plazo para subsanar")
    void observar(@PathVariable UUID id, @Valid @RequestBody Solicitudes.Comentario dto) {
        evaluacion.observar(id, dto.comentario());
    }

    @PostMapping("/postulaciones/{id}/conformidad")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_VERIFICAR')")
    void conforme(@PathVariable UUID id, @Valid @RequestBody Solicitudes.Conformidad dto) {
        evaluacion.declararConforme(id, dto.puntajeExpediente(), dto.motivo());
    }

    @PostMapping("/postulaciones/{id}/no-apto")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_VERIFICAR')")
    void noApto(@PathVariable UUID id, @Valid @RequestBody Solicitudes.Motivo dto) {
        evaluacion.declararNoApto(id, dto.motivo());
    }

    @PostMapping("/postulaciones/{id}/reverificacion")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_VERIFICAR')")
    void reverificar(@PathVariable UUID id) {
        evaluacion.reverificar(id);
    }

    @GetMapping("/vinculos")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_VERIFICAR')")
    List<Vistas.VinculoDto> vinculos() {
        return evaluacion.misVinculos(ContextoSeguridad.actual()).stream().map(Vistas.VinculoDto::de).toList();
    }

    @PostMapping("/vinculos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_VERIFICAR')")
    Vistas.VinculoDto declararVinculo(@Valid @RequestBody Solicitudes.Vinculo dto) {
        return Vistas.VinculoDto.de(evaluacion.declararVinculo(dto.dni(), dto.apellidos(), dto.parentesco(), ContextoSeguridad.actual()));
    }

    // ------------------------------------------------------------ méritos y reclamos

    @PostMapping("/convocatorias/{id}/cuadros/preliminar")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_GESTIONAR')")
    Map<String, Object> publicarPreliminar(@PathVariable UUID id) {
        var c = meritos.publicarPreliminar(id, ContextoSeguridad.actual());
        return Map.of("cuadroId", c.getId(), "sha256", c.getHash());
    }

    @PostMapping("/convocatorias/{id}/cuadros/definitivo")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_GESTIONAR')")
    Map<String, Object> publicarDefinitivo(@PathVariable UUID id) {
        var c = meritos.publicarDefinitivo(id, ContextoSeguridad.actual());
        return Map.of("cuadroId", c.getId(), "sha256", c.getHash());
    }

    @GetMapping("/convocatorias/{id}/cuadros/{tipo}")
    @PreAuthorize("hasAnyAuthority('NOMBRAMIENTO_GESTIONAR', 'NOMBRAMIENTO_VERIFICAR')")
    List<ConsultasNombramiento.FilaCuadro> cuadro(@PathVariable UUID id, @PathVariable CuadroMeritos.Tipo tipo) {
        return consultas.cuadro(id, tipo, false);
    }

    @GetMapping("/convocatorias/{id}/reclamos")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_VERIFICAR')")
    List<ConsultasNombramiento.ReclamoComite> reclamos(@PathVariable UUID id) {
        return consultas.reclamos(meritos.reclamos(id));
    }

    @PostMapping("/reclamos/{id}/resolucion")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_VERIFICAR')")
    void resolverReclamo(@PathVariable UUID id, @Valid @RequestBody Solicitudes.ResolucionReclamo dto) {
        meritos.resolverReclamo(id, dto.fundado(), dto.respuesta(), dto.puntajeExpedienteCorregido(), ContextoSeguridad.actual());
    }

    // ------------------------------------------------------------ conducción de la adjudicación

    @PostMapping("/convocatorias/{id}/adjudicacion/inicio")
    @PreAuthorize("hasAuthority('NOMBRAMIENTO_GESTIONAR')")
    void iniciarAdjudicacion(@PathVariable UUID id) {
        adjudicacion.iniciar(id);
    }

    @GetMapping("/convocatorias/{id}/adjudicacion")
    @PreAuthorize("hasAnyAuthority('NOMBRAMIENTO_GESTIONAR', 'NOMBRAMIENTO_ADJUDICACION_ASISTIDA')")
    ConsultasNombramiento.EstadoSala sala(@PathVariable UUID id) {
        return consultas.sala(id, true);
    }
}
