package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.datos.Minimizacion;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.nombramiento.dominio.Adjudicacion;
import pe.gob.dreica.sice.nombramiento.dominio.Alerta;
import pe.gob.dreica.sice.nombramiento.dominio.Convocatoria;
import pe.gob.dreica.sice.nombramiento.dominio.CuadroMeritos;
import pe.gob.dreica.sice.nombramiento.dominio.ObservacionDocumento;
import pe.gob.dreica.sice.nombramiento.dominio.OrdenMerito;
import pe.gob.dreica.sice.nombramiento.dominio.Plaza;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;
import pe.gob.dreica.sice.nombramiento.dominio.Reclamo;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioAdjudicaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioCuadros;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioObservaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioOrdenes;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPlazas;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPostulaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioReclamos;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioTurnos;
import pe.gob.dreica.sice.nombramiento.dominio.Resolucion;
import pe.gob.dreica.sice.nombramiento.dominio.TurnoAdjudicacion;
import pe.gob.dreica.sice.nombramiento.dominio.VerificacionDocumento;
import pe.gob.dreica.sice.organizacion.DirectorioUnidades;

/** Vistas de lectura del concurso para cada actor. Las públicas solo contienen datos minimizados. */
@Service
@Transactional(readOnly = true)
public class ConsultasNombramiento {

    private static final Set<String> ESTADOS_CON_RESULTADO = Set.of(Nombramiento.Estado.INSCRITO, Nombramiento.Estado.REGISTRO);

    private final RepositorioPostulaciones postulaciones;
    private final RepositorioObservaciones observaciones;
    private final RepositorioCuadros cuadros;
    private final RepositorioOrdenes ordenes;
    private final RepositorioReclamos reclamos;
    private final RepositorioTurnos turnos;
    private final RepositorioAdjudicaciones adjudicaciones;
    private final RepositorioPlazas plazas;
    private final ServicioAdjudicacion adjudicacion;
    private final ServicioResoluciones resoluciones;
    private final ServicioVerificacion verificacion;
    private final ServicioEvaluacion evaluacion;
    private final GestorDocumentos documentos;
    private final DirectorioUnidades unidades;
    private final Soporte soporte;

    public ConsultasNombramiento(RepositorioPostulaciones postulaciones, RepositorioObservaciones observaciones,
            RepositorioCuadros cuadros, RepositorioOrdenes ordenes, RepositorioReclamos reclamos, RepositorioTurnos turnos,
            RepositorioAdjudicaciones adjudicaciones, RepositorioPlazas plazas, ServicioAdjudicacion adjudicacion,
            ServicioResoluciones resoluciones, ServicioVerificacion verificacion, ServicioEvaluacion evaluacion,
            GestorDocumentos documentos, DirectorioUnidades unidades, Soporte soporte) {
        this.postulaciones = postulaciones;
        this.observaciones = observaciones;
        this.cuadros = cuadros;
        this.ordenes = ordenes;
        this.reclamos = reclamos;
        this.turnos = turnos;
        this.adjudicaciones = adjudicaciones;
        this.plazas = plazas;
        this.adjudicacion = adjudicacion;
        this.resoluciones = resoluciones;
        this.verificacion = verificacion;
        this.evaluacion = evaluacion;
        this.documentos = documentos;
        this.unidades = unidades;
        this.soporte = soporte;
    }

    // ------------------------------------------------------------ postulante

    public List<ResumenPostulacion> misPostulaciones(UsuarioActual actor) {
        return postulaciones.findByUsuarioIdOrderByInscritoEnDesc(actor.id()).stream().map(p -> {
            Convocatoria c = soporte.convocatoria(p.getConvocatoriaId());
            return new ResumenPostulacion(p.getId(), c.getId(), c.getNombre(), c.getFase().name(), p.getCodigoExpediente(),
                    p.getEstadoExpediente(), p.getEspecialidad());
        }).toList();
    }

    public DetallePostulacion detalle(UUID postulacionId, UsuarioActual actor) {
        Postulacion p = soporte.postulacionVisible(postulacionId, actor, Nombramiento.Permiso.GESTIONAR,
                Nombramiento.Permiso.VERIFICAR, Nombramiento.Permiso.ASISTIDA, Nombramiento.Permiso.PROYECTAR);
        Convocatoria c = soporte.convocatoria(p.getConvocatoriaId());
        Map<String, UUID> generados = generados(p.getExpedienteId());

        var obs = observaciones.findByPostulacionIdOrderByCreadaEn(p.getId()).stream()
                .filter(o -> o.getEstado() != ObservacionDocumento.Estado.BORRADOR)
                .map(o -> new ObservacionVista(o.getId(), o.getRequisitoCodigo(), o.getDescripcion(), o.getEstado().name(),
                        o.getPlazoHasta()))
                .toList();
        var merito = new LinkedHashMap<String, PuestoVista>();
        for (CuadroMeritos.Tipo tipo : CuadroMeritos.Tipo.values()) {
            cuadros.findFirstByConvocatoriaIdAndTipoOrderByPublicadoEnDesc(c.getId(), tipo)
                    .flatMap(cuadro -> ordenes.findByCuadroIdAndPostulacionId(cuadro.getId(), p.getId()))
                    .ifPresent(o -> merito.put(tipo.name(), new PuestoVista(o.getPuesto(), o.getPuntajeExamen(),
                            o.getPuntajeExpediente(), o.getBonificacionPct(), o.getPuntajeTotal())));
        }
        Reclamo reclamo = reclamos.findByPostulacionIdOrderByPresentadoEnDesc(p.getId()).stream().findFirst().orElse(null);
        TurnoAdjudicacion turno = adjudicacion.turno(p.getId());
        var reserva = adjudicacion.reservaActiva(p.getId());
        Adjudicacion adj = adjudicaciones.findByPostulacionIdAndVigenteTrue(p.getId()).orElse(null);
        Resolucion res = adj == null ? null : resoluciones.resolucionDe(adj.getId());
        var toma = res == null ? null : resoluciones.tomaDe(res.getId());

        boolean resultadoPublicado = !ESTADOS_CON_RESULTADO.contains(p.getEstadoExpediente());
        return new DetallePostulacion(p.getId(), p.getExpedienteId(), p.getCodigoExpediente(), p.getEstadoExpediente(),
                new ConvocatoriaVista(c.getId(), c.getCodigo(), c.getNombre(), c.getFase().name(), c.getReclamosHasta(),
                        c.getTrasladoMin(), c.getTrasladoMax(), c.getTiempoConfirmacionSeg()),
                new DatosVista(p.getDni(), p.getNombres(), p.getApellidos(), p.getDomicilio(), p.getCelular(), p.getCorreo(),
                        p.getInstitucionFormacion(), p.getAnioEgreso(), p.getEspecialidad(), p.getNivel(), p.getModalidad(),
                        nombreUnidad(p.getUgelId()), List.copyOf(p.tipos()), p.isDiscapacidad(), p.isLicenciadoFfaa()),
                new ExamenVista(p.getSedeExamen(), p.getFechaExamen(), p.getAsistioExamenEn() != null,
                        resultadoPublicado ? p.getPuntajeExamen() : null),
                p.getVerificacionEstado().name(), obs, merito,
                reclamo == null ? null : new ReclamoVista(reclamo.getId(), reclamo.getFundamento(), reclamo.getEstado().name(),
                        reclamo.getRespuesta()),
                turno == null ? null : new TurnoVista(turno.getPuesto(), turno.getEstado().name(), turno.getInicioEstimado(),
                        turno.getInicio(), turno.getFin()),
                reserva == null ? null : new ReservaVista(reserva.getId(), reserva.getPlazaId(),
                        plazas.findById(reserva.getPlazaId()).map(Plaza::getCodigoPlaza).orElse("-"), reserva.getExpiraEn()),
                adj == null ? null : adjudicacionVista(adj),
                res == null ? null : new ResolucionVista(res.getId(), res.getNumero(), res.getEstado().name(), res.getVersionId(),
                        res.getEscalafonCodigo(), res.getFirmadaEn()),
                toma == null ? null : new TomaVista(toma.getFechaAsuncion().toString(), toma.getActaVersionId()),
                generados.get(Nombramiento.Generado.CONSTANCIA));
    }

    private AdjudicacionVista adjudicacionVista(Adjudicacion a) {
        Plaza plaza = plazas.findById(a.getPlazaId()).orElseThrow();
        return new AdjudicacionVista(a.getId(), plaza.getCodigoPlaza(), plaza.getInstitucion().getNombre(),
                plaza.getInstitucion().getDistrito(), a.getTiempoTrasladoMin(), a.getModalidad().name(), a.getActaNumero(),
                a.getActaVersionId(), a.getActaFirmadaEn());
    }

    // ------------------------------------------------------------ comité

    public VerificacionVista verificacion(UUID postulacionId) {
        Postulacion p = soporte.postulacion(postulacionId);
        Map<String, VerificacionDocumento> semaforo = verificacion.vigentes(p.getId());
        var docs = new ArrayList<DocumentoVerificado>();
        for (var d : documentos.listar(p.getExpedienteId())) {
            if (d.generado() || d.versiones().isEmpty()) {
                continue;
            }
            var v = d.versiones().getFirst();
            var s = semaforo.get(d.requisitoCodigo());
            docs.add(new DocumentoVerificado(d.requisitoCodigo(), v.versionId(), v.nombreArchivo(), v.sha256(), v.cargadoEn(),
                    v.numero(), s == null ? null : s.getResultado().name(), s == null ? null : s.getServicio(),
                    s == null ? null : s.getDetalle(), s == null ? null : s.getVerificadoEn()));
        }
        var obs = observaciones.findByPostulacionIdOrderByCreadaEn(p.getId()).stream()
                .map(o -> new ObservacionVista(o.getId(), o.getRequisitoCodigo(), o.getDescripcion(), o.getEstado().name(),
                        o.getPlazoHasta()))
                .toList();
        var alertas = evaluacion.alertas(p.getId()).stream()
                .map(a -> new AlertaVista(a.getId(), a.getTipo().name(), a.getSeveridad().name(), a.getRequisitoCodigo(),
                        a.getDetalle(), a.getEstado().name(), a.getMotivoDecision()))
                .toList();
        return new VerificacionVista(p.getId(), p.getExpedienteId(), p.getCodigoExpediente(), p.nombreCompleto(), p.getDni(),
                p.getEspecialidad(), p.getNivel(), List.copyOf(p.tipos()), p.getEstadoExpediente(), p.getVerificacionEstado().name(),
                p.getPuntajeExamen(), p.getPuntajeExpediente(), docs, alertas, obs);
    }

    public EstadoSala sala(UUID convocatoriaId, boolean conNombres) {
        Convocatoria c = soporte.convocatoria(convocatoriaId);
        var filas = turnos.findByConvocatoriaIdOrderByPuesto(convocatoriaId).stream().map(t -> {
            Postulacion p = soporte.postulacion(t.getPostulacionId());
            return new TurnoSala(t.getPuesto(), conNombres ? p.getId() : null, p.nombreCompleto(), Minimizacion.dni(p.getDni()),
                    t.getEstado().name(), t.getInicioEstimado(), t.getInicio(), t.getFin(),
                    t.getModalidad() == null ? null : t.getModalidad().name());
        }).toList();
        Map<String, Long> conteo = new LinkedHashMap<>();
        for (Plaza.Estado e : Plaza.Estado.values()) {
            conteo.put(e.name(), plazas.countByConvocatoriaIdAndEstado(convocatoriaId, e));
        }
        return new EstadoSala(c.getId(), c.getNombre(), c.getFase().name(), c.getAdjudicacionIniciadaEn(),
                c.getTurnosSimultaneos(), conteo, filas, soporte.ahora());
    }

    public List<FilaResolucion> resoluciones(UUID convocatoriaId) {
        return resoluciones.adjudicacionesConActa(convocatoriaId).stream().map(a -> {
            Postulacion p = soporte.postulacion(a.getPostulacionId());
            Plaza plaza = plazas.findById(a.getPlazaId()).orElseThrow();
            Resolucion r = resoluciones.resolucionDe(a.getId());
            var toma = r == null ? null : resoluciones.tomaDe(r.getId());
            return new FilaResolucion(a.getId(), p.getId(), p.getExpedienteId(), p.getCodigoExpediente(), p.nombreCompleto(),
                    p.getDni(), plaza.getCodigoPlaza(), plaza.getInstitucion().getNombre(), a.getActaNumero(), a.getActaVersionId(),
                    r == null ? null : r.getId(), r == null ? null : r.getNumero(), r == null ? "SIN_PROYECTO" : r.getEstado().name(),
                    r == null ? null : r.getObservacion(), r == null ? null : r.getProyectoVersionId(),
                    r == null ? null : r.getVersionId(), r == null ? null : r.getEscalafonCodigo(), toma != null);
        }).toList();
    }

    public List<FilaCuadro> cuadro(UUID convocatoriaId, CuadroMeritos.Tipo tipo, boolean publico) {
        return cuadros.findFirstByConvocatoriaIdAndTipoOrderByPublicadoEnDesc(convocatoriaId, tipo)
                .map(cuadro -> ordenes.findByCuadroIdOrderByPuesto(cuadro.getId()).stream().map(o -> fila(o, publico)).toList())
                .orElse(List.of());
    }

    private FilaCuadro fila(OrdenMerito o, boolean publico) {
        Postulacion p = soporte.postulacion(o.getPostulacionId());
        return new FilaCuadro(o.getPuesto(), publico ? null : p.getId(), p.nombreCompleto(),
                publico ? Minimizacion.dni(p.getDni()) : p.getDni(), p.getEspecialidad(), o.getPuntajeExamen(),
                o.getPuntajeExpediente(), o.getBonificacionPct(), o.getPuntajeTotal());
    }

    public Map<String, Object> metadatosCuadro(UUID convocatoriaId, CuadroMeritos.Tipo tipo) {
        return cuadros.findFirstByConvocatoriaIdAndTipoOrderByPublicadoEnDesc(convocatoriaId, tipo)
                .<Map<String, Object>>map(c -> Map.of("tipo", tipo.name(), "publicadoEn", c.getPublicadoEn(), "sha256", c.getHash()))
                .orElse(Map.of());
    }

    public List<ReclamoComite> reclamos(List<Reclamo> lista) {
        return lista.stream().map(r -> {
            Postulacion p = soporte.postulacion(r.getPostulacionId());
            return new ReclamoComite(r.getId(), p.getId(), p.getCodigoExpediente(), p.nombreCompleto(), r.getFundamento(),
                    r.getEstado().name(), r.getPresentadoEn(), r.getRespuesta(), p.getPuntajeExpediente());
        }).toList();
    }

    // ------------------------------------------------------------ transparencia (datos minimizados)

    public List<PlazaPublica> plazasPublicas(UUID convocatoriaId) {
        return plazas.findByConvocatoriaIdOrderByCodigoPlaza(convocatoriaId).stream()
                .map(p -> new PlazaPublica(p.getCodigoPlaza(), p.getInstitucion().getNombre(), p.getInstitucion().getCodigoModular(),
                        p.getInstitucion().getDistrito(), nombreUnidad(p.getInstitucion().getUgelId()), p.getNivel(),
                        p.getEspecialidad(), List.copyOf(p.tiposPlaza()), p.getEstado().name()))
                .toList();
    }

    public List<ResultadoPublico> resultadosExamen(UUID convocatoriaId) {
        return postulaciones.findByConvocatoriaIdOrderByInscritoEn(convocatoriaId).stream()
                .filter(p -> !ESTADOS_CON_RESULTADO.contains(p.getEstadoExpediente()))
                .map(p -> new ResultadoPublico(p.nombreCompleto(), Minimizacion.dni(p.getDni()), p.getEspecialidad(),
                        p.getPuntajeExamen(), !Nombramiento.Estado.NO_APROBO.equals(p.getEstadoExpediente())))
                .toList();
    }

    public List<AdjudicacionPublica> adjudicacionesPublicas(UUID convocatoriaId) {
        return adjudicaciones.findByConvocatoriaIdAndVigenteTrueOrderByAdjudicadaEn(convocatoriaId).stream().map(a -> {
            Postulacion p = soporte.postulacion(a.getPostulacionId());
            Plaza plaza = plazas.findById(a.getPlazaId()).orElseThrow();
            Resolucion r = resoluciones.resolucionDe(a.getId());
            boolean firmada = r != null && r.getEstado() == Resolucion.Estado.FIRMADA;
            return new AdjudicacionPublica(p.nombreCompleto(), Minimizacion.dni(p.getDni()), plaza.getCodigoPlaza(),
                    plaza.getInstitucion().getNombre(), plaza.getInstitucion().getDistrito(), a.getAdjudicadaEn(),
                    a.getModalidad().name(), firmada ? r.getNumero() : null, firmada ? r.getFirmadaEn() : null);
        }).toList();
    }

    private Map<String, UUID> generados(UUID expedienteId) {
        Map<String, UUID> resultado = new HashMap<>();
        documentos.listar(expedienteId).stream().filter(GestorDocumentos.DocumentoResumen::generado)
                .forEach(d -> resultado.put(d.requisitoCodigo(), d.versiones().getFirst().versionId()));
        return resultado;
    }

    private String nombreUnidad(UUID id) {
        return id == null ? "-" : unidades.porId(id).map(DirectorioUnidades.UnidadResumen::nombre).orElse("-");
    }

    // ------------------------------------------------------------ vistas

    public record ResumenPostulacion(UUID id, UUID convocatoriaId, String convocatoria, String fase, String codigoExpediente,
            String estado, String especialidad) {
    }

    public record ConvocatoriaVista(UUID id, String codigo, String nombre, String fase, Instant reclamosHasta,
            int trasladoMin, int trasladoMax, int tiempoConfirmacionSeg) {
    }

    public record DatosVista(String dni, String nombres, String apellidos, String domicilio, String celular, String correo,
            String institucionFormacion, int anioEgreso, String especialidad, String nivel, String modalidad, String ugel,
            List<String> tiposPlaza, boolean discapacidad, boolean licenciadoFfaa) {
    }

    public record ExamenVista(String sede, Instant fecha, boolean asistio, BigDecimal puntaje) {
    }

    public record ObservacionVista(UUID id, String requisito, String descripcion, String estado, Instant plazoHasta) {
    }

    public record PuestoVista(int puesto, BigDecimal examen, BigDecimal expediente, BigDecimal bonificacionPct,
            BigDecimal total) {
    }

    public record ReclamoVista(UUID id, String fundamento, String estado, String respuesta) {
    }

    public record TurnoVista(int puesto, String estado, Instant inicioEstimado, Instant inicio, Instant fin) {
    }

    public record ReservaVista(UUID id, UUID plazaId, String codigoPlaza, Instant expiraEn) {
    }

    public record AdjudicacionVista(UUID id, String codigoPlaza, String institucion, String distrito, int minutosTraslado,
            String modalidad, String actaNumero, UUID actaVersionId, Instant actaFirmadaEn) {
    }

    public record ResolucionVista(UUID id, String numero, String estado, UUID versionId, String escalafon, Instant firmadaEn) {
    }

    public record TomaVista(String fechaAsuncion, UUID actaVersionId) {
    }

    public record DetallePostulacion(UUID id, UUID expedienteId, String codigoExpediente, String estado,
            ConvocatoriaVista convocatoria, DatosVista datos, ExamenVista examen, String verificacion,
            List<ObservacionVista> observaciones, Map<String, PuestoVista> merito, ReclamoVista reclamo, TurnoVista turno,
            ReservaVista reserva, AdjudicacionVista adjudicacion, ResolucionVista resolucion, TomaVista tomaPosesion,
            UUID constanciaVersionId) {
    }

    public record DocumentoVerificado(String requisito, UUID versionId, String nombreArchivo, String sha256, Instant cargadoEn,
            int version, String semaforo, String servicio, String detalle, Instant verificadoEn) {
    }

    public record AlertaVista(UUID id, String tipo, String severidad, String requisito, String detalle, String estado,
            String motivoDecision) {
    }

    public record VerificacionVista(UUID postulacionId, UUID expedienteId, String codigo, String postulante, String dni,
            String especialidad, String nivel, List<String> tiposPlaza, String estado, String verificacion,
            BigDecimal puntajeExamen, BigDecimal puntajeExpediente, List<DocumentoVerificado> documentos,
            List<AlertaVista> alertas, List<ObservacionVista> observaciones) {
    }

    public record TurnoSala(int puesto, UUID postulacionId, String postulante, String dni, String estado,
            Instant inicioEstimado, Instant inicio, Instant fin, String modalidad) {
    }

    public record EstadoSala(UUID convocatoriaId, String convocatoria, String fase, Instant iniciadaEn, int turnosSimultaneos,
            Map<String, Long> plazas, List<TurnoSala> turnos, Instant horaServidor) {
    }

    public record FilaResolucion(UUID adjudicacionId, UUID postulacionId, UUID expedienteId, String codigoExpediente,
            String postulante, String dni, String plaza, String institucion, String acta, UUID actaVersionId,
            UUID resolucionId, String numero, String estado, String observacion, UUID proyectoVersionId, UUID versionId,
            String escalafon, boolean posesionTomada) {
    }

    public record FilaCuadro(int puesto, UUID postulacionId, String postulante, String dni, String especialidad,
            BigDecimal examen, BigDecimal expediente, BigDecimal bonificacionPct, BigDecimal total) {
    }

    public record ReclamoComite(UUID id, UUID postulacionId, String codigo, String postulante, String fundamento,
            String estado, Instant presentadoEn, String respuesta, BigDecimal puntajeExpedienteActual) {
    }

    public record PlazaPublica(String codigoPlaza, String institucion, String codigoModular, String distrito, String ugel,
            String nivel, String especialidad, List<String> tipos, String estado) {
    }

    public record ResultadoPublico(String postulante, String dni, String especialidad, BigDecimal puntaje, boolean aprobado) {
    }

    public record AdjudicacionPublica(String docente, String dni, String plaza, String institucion, String distrito,
            Instant adjudicadaEn, String modalidad, String resolucion, Instant resolucionFirmadaEn) {
    }
}
