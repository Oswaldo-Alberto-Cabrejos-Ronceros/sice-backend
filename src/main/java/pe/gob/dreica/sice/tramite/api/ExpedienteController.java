package pe.gob.dreica.sice.tramite.api;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.identidad.DirectorioUsuarios;
import pe.gob.dreica.sice.tramite.aplicacion.Permisos;
import pe.gob.dreica.sice.tramite.aplicacion.PoliticaAcceso;
import pe.gob.dreica.sice.tramite.aplicacion.ServicioCargos;
import pe.gob.dreica.sice.tramite.aplicacion.ServicioConsultas;
import pe.gob.dreica.sice.tramite.aplicacion.ServicioDerivaciones;
import pe.gob.dreica.sice.tramite.aplicacion.ServicioExpedientes;
import pe.gob.dreica.sice.tramite.api.DtosTramite.AccionDto;
import pe.gob.dreica.sice.tramite.api.DtosTramite.CargoDto;
import pe.gob.dreica.sice.tramite.api.DtosTramite.DerivacionPendienteDto;
import pe.gob.dreica.sice.tramite.api.DtosTramite.DocumentoDto;
import pe.gob.dreica.sice.tramite.api.DtosTramite.ExpedienteDetalle;
import pe.gob.dreica.sice.tramite.api.DtosTramite.ExpedienteFila;
import pe.gob.dreica.sice.tramite.api.DtosTramite.ItemChecklistDto;
import pe.gob.dreica.sice.tramite.api.DtosTramite.NuevoExpediente;
import pe.gob.dreica.sice.tramite.api.DtosTramite.Referencia;
import pe.gob.dreica.sice.tramite.api.DtosTramite.SolicitudCargo;
import pe.gob.dreica.sice.tramite.api.DtosTramite.SolicitudDerivacion;
import pe.gob.dreica.sice.tramite.api.DtosTramite.SolicitudTransicion;
import pe.gob.dreica.sice.tramite.api.DtosTramite.VersionCargadaDto;
import pe.gob.dreica.sice.tramite.dominio.Expediente;

@RestController
@RequestMapping("/api/expedientes")
@Tag(name = "Expedientes")
class ExpedienteController {

    private final ServicioExpedientes expedientes;
    private final ServicioConsultas consultas;
    private final ServicioDerivaciones derivaciones;
    private final ServicioCargos cargos;
    private final GestorDocumentos documentos;
    private final DirectorioUsuarios usuarios;
    private final PoliticaAcceso acceso;
    private final TramiteMapper mapper;
    private final Clock reloj;

    ExpedienteController(ServicioExpedientes expedientes, ServicioConsultas consultas,
            ServicioDerivaciones derivaciones, ServicioCargos cargos, GestorDocumentos documentos,
            DirectorioUsuarios usuarios, PoliticaAcceso acceso, TramiteMapper mapper, Clock reloj) {
        this.expedientes = expedientes;
        this.consultas = consultas;
        this.derivaciones = derivaciones;
        this.cargos = cargos;
        this.documentos = documentos;
        this.usuarios = usuarios;
        this.acceso = acceso;
        this.mapper = mapper;
        this.reloj = reloj;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('EXPEDIENTE_CREAR')")
    @Operation(summary = "Registra un expediente. Mesa de Partes puede registrarlo a nombre de otra persona (DNI).")
    @Transactional
    ExpedienteDetalle crear(@Valid @RequestBody NuevoExpediente dto) {
        UsuarioActual actor = ContextoSeguridad.actual();
        UUID solicitante = actor.id();
        if (dto.dniSolicitante() != null && !dto.dniSolicitante().equals(actor.dni())) {
            if (!actor.tienePermiso(Permisos.EXPEDIENTE_VER_TODOS)) {
                throw new ReglaNegocioException("registro-terceros", "Solo Mesa de Partes registra a nombre de terceros.");
            }
            solicitante = usuarios.porDni(dto.dniSolicitante())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Usuario con DNI", dto.dniSolicitante())).id();
        }
        var creado = expedientes.crear(dto.tipoTramite(), dto.asunto(), solicitante, dto.atributos());
        return detalle(creado.id());
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "Lista expedientes: bandeja de trabajo, mis solicitudes o todos (según permiso)")
    Page<ExpedienteFila> listar(@RequestParam(defaultValue = "BANDEJA") ServicioConsultas.Vista vista,
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Boolean vencidos,
            @PageableDefault(size = 20, sort = "abiertoEn", direction = Sort.Direction.DESC) Pageable pagina) {
        var ahora = reloj.instant();
        return consultas.buscar(ContextoSeguridad.actual(), vista, texto, estado, vencidos, pagina)
                .map(e -> mapper.fila(e, ahora));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    ExpedienteDetalle detalle(@PathVariable UUID id) {
        UsuarioActual actor = ContextoSeguridad.actual();
        Expediente e = expedientes.cargarVisible(id, actor);
        var checklist = expedientes.checklist(e).stream()
                .map(i -> new ItemChecklistDto(i.codigo(), i.nombre(), i.descripcion(), i.obligatorio(), i.cumplido()))
                .toList();
        List<AccionDto> acciones = expedientes.transicionesDisponibles(e, actor).stream()
                .map(ev -> new AccionDto(ev.transicion().getCodigoAccion(), ev.transicion().getNombre(),
                        ev.transicion().getDestino().getNombre(), ev.transicion().isRequiereComentario(),
                        ev.habilitada(), ev.motivo()))
                .toList();
        var pendiente = consultas.derivacionPendiente(e.getId()).map(d -> new DerivacionPendienteDto(d.id(),
                d.unidadDestino(), d.motivo(), d.derivadoEn(),
                actor.id().equals(d.usuarioDestinoId()) || (d.usuarioDestinoId() == null && usuarios.porId(actor.id())
                        .map(u -> d.unidadDestinoId().equals(u.unidadOrganicaId())).orElse(false))))
                .orElse(null);
        var ids = new java.util.HashSet<UUID>();
        ids.add(e.getSolicitanteId());
        if (e.getResponsableActualId() != null) {
            ids.add(e.getResponsableActualId());
        }
        var nombres = usuarios.porIds(ids);
        var solicitante = nombres.get(e.getSolicitanteId());
        var responsable = e.getResponsableActualId() == null ? null : nombres.get(e.getResponsableActualId());
        return new ExpedienteDetalle(e.getId(), e.getCodigo(),
                new Referencia(e.getTipoTramite().getId(), e.getTipoTramite().getCodigo(), e.getTipoTramite().getNombre()),
                e.getAsunto(),
                new Referencia(e.getEstado().getId(), e.getEstado().getCodigo(), e.getEstado().getNombre()),
                e.getEstado().isEsFinal(),
                e.getUnidadActualId() == null ? null
                        : new Referencia(e.getUnidadActualId(), null, consultas.nombreUnidad(e.getUnidadActualId())),
                responsable == null ? null : new Referencia(responsable.id(), null, responsable.nombreCompleto()),
                solicitante == null ? null : new Referencia(solicitante.id(), solicitante.dni(), solicitante.nombreCompleto()),
                e.getAbiertoEn(), e.getVenceEn(), e.vencido(reloj.instant()), e.getCerradoEn(),
                checklist, acciones, pendiente,
                acceso.puedeCargarDocumentos(e, actor),
                !e.cerrado() && actor.tienePermiso(Permisos.EXPEDIENTE_DERIVAR) && pendiente == null,
                !e.cerrado() && actor.tienePermiso(Permisos.CARGO_EMITIR));
    }

    @GetMapping("/{id}/linea-tiempo")
    @Transactional(readOnly = true)
    List<ServicioConsultas.EntradaLineaTiempo> lineaTiempo(@PathVariable UUID id) {
        return consultas.lineaTiempo(expedientes.cargarVisible(id, ContextoSeguridad.actual()));
    }

    @PostMapping("/{id}/transiciones")
    @Operation(summary = "Ejecuta una acción del flujo sobre el expediente")
    @Transactional
    ExpedienteDetalle transitar(@PathVariable UUID id, @Valid @RequestBody SolicitudTransicion dto) {
        expedientes.ejecutarTransicion(id, dto.accion(), dto.comentario() == null ? "" : dto.comentario());
        return detalle(id);
    }

    @GetMapping("/{id}/documentos")
    @Transactional(readOnly = true)
    List<DocumentoDto> documentos(@PathVariable UUID id) {
        expedientes.cargarVisible(id, ContextoSeguridad.actual());
        return documentos.listar(id).stream().map(mapper::documento).toList();
    }

    @PostMapping(path = "/{id}/documentos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('DOCUMENTO_CARGAR')")
    @Transactional
    @Operation(summary = "Carga un PDF para un requisito del checklist (crea una nueva versión si ya existía)")
    VersionCargadaDto cargar(@PathVariable UUID id, @RequestParam String requisito,
            @RequestPart("archivo") MultipartFile archivo) throws IOException {
        UsuarioActual actor = ContextoSeguridad.actual();
        Expediente e = expedientes.cargarVisible(id, actor);
        if (!acceso.puedeCargarDocumentos(e, actor)) {
            throw new ReglaNegocioException("carga-no-permitida", "No puede cargar documentos en este expediente.");
        }
        boolean requisitoAplicable = expedientes.checklist(e).stream().anyMatch(i -> i.codigo().equals(requisito));
        if (!requisitoAplicable) {
            throw new ReglaNegocioException("requisito-no-aplicable", "El requisito no corresponde a este expediente.");
        }
        expedientes.validarCarga(e, requisito, actor);
        var v = documentos.registrarVersion(id, requisito, archivo.getOriginalFilename(), archivo.getBytes(), actor.id());
        return new VersionCargadaDto(v.versionId(), v.numero(), v.sha256(), v.tamano(), !v.duplicadoEnExpedientes().isEmpty());
    }

    @GetMapping("/{id}/documentos/{versionId}/contenido")
    @Transactional(readOnly = true)
    ResponseEntity<byte[]> descargar(@PathVariable UUID id, @PathVariable UUID versionId) {
        expedientes.cargarVisible(id, ContextoSeguridad.actual());
        var contenido = documentos.contenido(id, versionId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(contenido.nombreArchivo()).build().toString())
                .header("X-Content-SHA256", contenido.sha256())
                .header("X-Content-Type-Options", "nosniff")
                .body(contenido.bytes());
    }

    @PostMapping("/{id}/derivaciones")
    @PreAuthorize("hasAuthority('EXPEDIENTE_DERIVAR')")
    @Transactional
    ExpedienteDetalle derivar(@PathVariable UUID id, @Valid @RequestBody SolicitudDerivacion dto) {
        derivaciones.derivar(id, dto.unidadDestinoId(), dto.usuarioDestinoId(), dto.motivo());
        return detalle(id);
    }

    @PostMapping("/{id}/derivaciones/{derivacionId}/recepcion")
    @Transactional
    ExpedienteDetalle recibir(@PathVariable UUID id, @PathVariable UUID derivacionId) {
        derivaciones.recibir(id, derivacionId);
        return detalle(id);
    }

    @GetMapping("/{id}/cargos")
    @Transactional(readOnly = true)
    List<CargoDto> cargos(@PathVariable UUID id) {
        expedientes.cargarVisible(id, ContextoSeguridad.actual());
        return cargos.listar(id).stream().map(mapper::cargo).toList();
    }

    @PostMapping("/{id}/cargos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CARGO_EMITIR')")
    @Transactional
    CargoDto emitirCargo(@PathVariable UUID id, @Valid @RequestBody SolicitudCargo dto) {
        Expediente e = expedientes.cargarVisible(id, ContextoSeguridad.actual());
        String motivo = dto.motivo() == null || dto.motivo().isBlank() ? "Recepción de expediente" : dto.motivo();
        return mapper.cargo(cargos.emitir(e, motivo));
    }
}
