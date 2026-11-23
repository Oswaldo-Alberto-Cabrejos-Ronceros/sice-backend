package pe.gob.dreica.sice.tramite.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.config.ConfigReloj;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.json.JsonCanonico;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.organizacion.CalendarioHabil;
import pe.gob.dreica.sice.tramite.EventosTramite;
import pe.gob.dreica.sice.tramite.MotorTramites;
import pe.gob.dreica.sice.tramite.dominio.Estado;
import pe.gob.dreica.sice.tramite.dominio.EvaluadorCondiciones;
import pe.gob.dreica.sice.tramite.dominio.Expediente;
import pe.gob.dreica.sice.tramite.dominio.Movimiento;
import pe.gob.dreica.sice.tramite.dominio.RepositorioExpedientes;
import pe.gob.dreica.sice.tramite.dominio.RepositorioMovimientos;
import pe.gob.dreica.sice.tramite.dominio.RepositorioTiposTramite;
import pe.gob.dreica.sice.tramite.dominio.RequisitoDocumental;
import pe.gob.dreica.sice.tramite.dominio.TipoTramite;
import pe.gob.dreica.sice.tramite.dominio.Transicion;
import pe.gob.dreica.sice.tramite.spi.ContextoTransicion;
import pe.gob.dreica.sice.tramite.spi.EfectoTransicion;
import pe.gob.dreica.sice.tramite.spi.GuardaCargaDocumento;
import pe.gob.dreica.sice.tramite.spi.GuardaTransicion;
import pe.gob.dreica.sice.tramite.spi.ProveedorAtributos;
import pe.gob.dreica.sice.tramite.spi.ResultadoGuarda;

@Service
public class ServicioExpedientes implements MotorTramites {

    private final RepositorioExpedientes expedientes;
    private final RepositorioTiposTramite tipos;
    private final RepositorioMovimientos movimientos;
    private final GestorDocumentos documentos;
    private final CalendarioHabil calendario;
    private final PoliticaAcceso acceso;
    private final ServicioCargos cargos;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;
    private final List<GuardaTransicion> guardas;
    private final List<EfectoTransicion> efectos;
    private final List<ProveedorAtributos> proveedores;
    private final List<GuardaCargaDocumento> guardasCarga;

    public ServicioExpedientes(RepositorioExpedientes expedientes, RepositorioTiposTramite tipos,
            RepositorioMovimientos movimientos, GestorDocumentos documentos, CalendarioHabil calendario,
            PoliticaAcceso acceso, ServicioCargos cargos, ApplicationEventPublisher eventos, Clock reloj,
            ObjectProvider<GuardaTransicion> guardas, ObjectProvider<EfectoTransicion> efectos,
            ObjectProvider<ProveedorAtributos> proveedores, ObjectProvider<GuardaCargaDocumento> guardasCarga) {
        this.expedientes = expedientes;
        this.tipos = tipos;
        this.movimientos = movimientos;
        this.documentos = documentos;
        this.calendario = calendario;
        this.acceso = acceso;
        this.cargos = cargos;
        this.eventos = eventos;
        this.reloj = reloj;
        this.guardas = guardas.orderedStream().toList();
        this.efectos = efectos.orderedStream().toList();
        this.proveedores = proveedores.orderedStream().toList();
        this.guardasCarga = guardasCarga.orderedStream().toList();
    }

    // ---------------------------------------------------------------- creación

    @Override
    @Transactional
    public ExpedienteResumen crear(String codigoTipo, String asunto, UUID solicitanteId, Map<String, Object> atributos) {
        TipoTramite tipo = tipos.findFirstByCodigoAndActivoTrue(codigoTipo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Tipo de trámite", codigoTipo));
        Instant ahora = ahora();
        String codigo = "DREI-%d-%s-%06d".formatted(Year.now(reloj.withZone(ConfigReloj.ZONA_LIMA)).getValue(),
                tipo.getSigla(), expedientes.siguienteNumero());
        Estado inicial = tipo.estadoInicial();
        var expediente = new Expediente(codigo, tipo, asunto, solicitanteId,
                JsonCanonico.escribir(atributos == null ? Map.of() : atributos), ahora, vencimiento(inicial, ahora));
        expedientes.save(expediente);
        UUID actor = ContextoSeguridad.idActualONulo();
        movimientos.save(new Movimiento(expediente.getId(), "CREAR", null, inicial.getCodigo(), null,
                actor, ahora, null, 0));
        eventos.publishEvent(new EventosTramite.ExpedienteCreado(expediente.getId(), codigo, tipo.getCodigo(),
                inicial.getCodigo(), solicitanteId, actor));
        return resumen(expediente);
    }

    // ------------------------------------------------------------- transiciones

    @Override
    @Transactional
    public ExpedienteResumen ejecutarTransicion(UUID expedienteId, String codigoAccion, String comentario) {
        return ejecutarTransicion(expedienteId, codigoAccion, comentario, Map.of());
    }

    @Override
    @Transactional
    public ExpedienteResumen ejecutarTransicion(UUID expedienteId, String codigoAccion, String comentario,
            Map<String, Object> datosAuditoria) {
        UsuarioActual actor = ContextoSeguridad.actual();
        Expediente e = cargar(expedienteId);
        acceso.exigirVer(e, actor);
        return ejecutar(e, codigoAccion, comentario, actor, datosAuditoria);
    }

    @Override
    @Transactional
    public ExpedienteResumen ejecutarTransicionSistema(UUID expedienteId, String codigoAccion, String comentario) {
        return ejecutarTransicionSistema(expedienteId, codigoAccion, comentario, Map.of());
    }

    @Override
    @Transactional
    public ExpedienteResumen ejecutarTransicionSistema(UUID expedienteId, String codigoAccion, String comentario,
            Map<String, Object> datosAuditoria) {
        return ejecutar(cargar(expedienteId), codigoAccion, comentario, null, datosAuditoria);
    }

    @Override
    @Transactional
    public void reasignar(UUID expedienteId, UUID unidadId) {
        cargar(expedienteId).derivar(unidadId, null);
    }

    private ExpedienteResumen ejecutar(Expediente e, String codigoAccion, String comentario, UsuarioActual actor,
            Map<String, Object> datosAuditoria) {
        if (e.cerrado()) {
            throw new ConflictoException("expediente-cerrado", "El expediente " + e.getCodigo() + " ya está cerrado.");
        }
        Transicion t = e.getTipoTramite().transicionesDesde(e.getEstado()).stream()
                .filter(x -> x.getCodigoAccion().equals(codigoAccion))
                .findFirst()
                .orElseThrow(() -> new ConflictoException("transicion-invalida",
                        "La acción " + codigoAccion + " no está disponible en el estado " + e.getEstado().getNombre() + "."));
        var evaluacion = evaluar(e, t, actor, comentario);
        if (!evaluacion.habilitada()) {
            throw new ReglaNegocioException("transicion-bloqueada", evaluacion.motivo());
        }
        Instant ahora = ahora();
        String origen = e.getEstado().getCodigo();
        Instant venciaEn = e.getVenceEn();
        long segundos = e.transitar(t, ahora, vencimiento(t.getDestino(), ahora)).toSeconds();
        String hito = t.getHito() == null ? null : t.getHito().getCodigo();
        UUID actorId = actor == null ? null : actor.id();
        movimientos.save(new Movimiento(e.getId(), codigoAccion, origen, t.getDestino().getCodigo(), hito, actorId,
                ahora, comentario, segundos, venciaEn));
        // Los efectos corren antes de publicar el evento para que puedan completar los datos de auditoría.
        var contexto = contexto(e, t, actor, comentario);
        if (datosAuditoria != null) {
            contexto.datosAuditoria().putAll(datosAuditoria);
        }
        efectos.stream()
                .filter(f -> f.codigoTipoTramite().equals(e.getTipoTramite().getCodigo())
                        && f.codigoAccion().equals(codigoAccion))
                .forEach(f -> f.aplicar(contexto));
        eventos.publishEvent(new EventosTramite.TransicionEjecutada(e.getId(), e.getCodigo(),
                e.getTipoTramite().getCodigo(), codigoAccion, origen, t.getDestino().getCodigo(), hito, segundos, actorId,
                Map.copyOf(contexto.datosAuditoria()), comentario));
        if (t.isEmiteCargo()) {
            cargos.emitir(e, "Registro de: " + t.getNombre());
        }
        return resumen(e);
    }

    /** Evalúa permiso, solicitante, comentario, checklist y guardas SPI, en ese orden. */
    public EvaluacionTransicion evaluar(Expediente e, Transicion t, UsuarioActual actor, String comentario) {
        if (actor != null) {
            if (!actor.tienePermiso(t.getPermisoRequerido())) {
                return EvaluacionTransicion.bloqueada(t, "No tiene el permiso " + t.getPermisoRequerido() + ".");
            }
            if (t.isSoloSolicitante() && !acceso.esSolicitante(e, actor)) {
                return EvaluacionTransicion.bloqueada(t, "Solo el solicitante puede realizar esta acción.");
            }
        }
        if (t.isRequiereComentario() && comentario != null && comentario.isBlank()) {
            return EvaluacionTransicion.bloqueada(t, "Debe ingresar un comentario o fundamento.");
        }
        if (t.isRequiereChecklistCompleto()) {
            var faltantes = checklist(e).stream()
                    .filter(i -> i.obligatorio() && !i.cumplido())
                    .map(ItemChecklist::nombre)
                    .toList();
            if (!faltantes.isEmpty()) {
                return EvaluacionTransicion.bloqueada(t, "Faltan documentos obligatorios: " + String.join(", ", faltantes) + ".");
            }
        }
        var contexto = contexto(e, t, actor, comentario);
        for (GuardaTransicion g : guardas) {
            if (g.codigoTipoTramite().equals(e.getTipoTramite().getCodigo())
                    && g.codigoAccion().equals(t.getCodigoAccion())) {
                ResultadoGuarda r = g.evaluar(contexto);
                if (!r.permitida()) {
                    return EvaluacionTransicion.bloqueada(t, r.motivo());
                }
            }
        }
        return new EvaluacionTransicion(t, true, null);
    }

    /** Acciones visibles para el usuario: las que tiene permiso de ejecutar, habilitadas o con el motivo del bloqueo. */
    @Transactional(readOnly = true)
    public List<EvaluacionTransicion> transicionesDisponibles(Expediente e, UsuarioActual actor) {
        if (e.cerrado()) {
            return List.of();
        }
        return e.getTipoTramite().transicionesDesde(e.getEstado()).stream()
                .filter(t -> actor.tienePermiso(t.getPermisoRequerido()))
                .filter(t -> !t.isSoloSolicitante() || acceso.esSolicitante(e, actor))
                .map(t -> evaluar(e, t, actor, null))
                .toList();
    }

    /** Aplica las reglas de carga propias del proceso (SPI). Lanza ReglaNegocioException si no se permite. */
    public void validarCarga(Expediente e, String requisitoCodigo, UsuarioActual actor) {
        for (GuardaCargaDocumento g : guardasCarga) {
            if (g.codigoTipoTramite().equals(e.getTipoTramite().getCodigo())) {
                ResultadoGuarda r = g.evaluar(e.getId(), e.getEstado().getCodigo(), requisitoCodigo, actor);
                if (!r.permitida()) {
                    throw new ReglaNegocioException("carga-no-permitida", r.motivo());
                }
            }
        }
    }

    // ---------------------------------------------------------------- checklist

    @Transactional(readOnly = true)
    public List<ItemChecklist> checklist(Expediente e) {
        Map<String, Object> atributos = atributos(e);
        Set<String> cargados = documentos.requisitosConDocumento(e.getId());
        List<ItemChecklist> items = new ArrayList<>();
        for (RequisitoDocumental r : e.getTipoTramite().requisitosOrdenados()) {
            if (EvaluadorCondiciones.evaluar(JsonCanonico.leerMapa(r.getCondicion()), atributos)) {
                items.add(new ItemChecklist(r.getCodigo(), r.getNombre(), r.getDescripcion(), r.isObligatorio(),
                        cargados.contains(r.getCodigo()), r.getServicioVerificacion()));
            }
        }
        return items;
    }

    public Map<String, Object> atributos(Expediente e) {
        Map<String, Object> resultado = new HashMap<>(JsonCanonico.leerMapa(e.getAtributos()));
        proveedores.stream()
                .filter(p -> p.codigoTipoTramite().equals(e.getTipoTramite().getCodigo()))
                .forEach(p -> resultado.putAll(p.atributos(e.getId())));
        return resultado;
    }

    // ------------------------------------------------------------- consultas

    @Override
    @Transactional(readOnly = true)
    public ExpedienteResumen obtener(UUID expedienteId) {
        return resumen(cargar(expedienteId));
    }

    @Override
    @Transactional
    public void actualizarAtributos(UUID expedienteId, Map<String, Object> atributos) {
        Expediente e = cargar(expedienteId);
        Map<String, Object> combinados = new HashMap<>(JsonCanonico.leerMapa(e.getAtributos()));
        combinados.putAll(atributos);
        e.reemplazarAtributos(JsonCanonico.escribir(combinados));
    }

    @Transactional(readOnly = true)
    public Expediente cargarVisible(UUID expedienteId, UsuarioActual actor) {
        Expediente e = cargar(expedienteId);
        acceso.exigirVer(e, actor);
        return e;
    }

    Expediente cargar(UUID expedienteId) {
        return expedientes.findById(expedienteId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Expediente", expedienteId));
    }

    private ContextoTransicion contexto(Expediente e, Transicion t, UsuarioActual actor, String comentario) {
        return new ContextoTransicion(e.getId(), e.getCodigo(), e.getTipoTramite().getCodigo(), t.getCodigoAccion(),
                t.getOrigen().getCodigo(), t.getDestino().getCodigo(), actor, comentario, atributos(e), new HashMap<>());
    }

    private Instant vencimiento(Estado estado, Instant desde) {
        var plazo = estado.getPlazo();
        if (estado.isEsFinal() || !plazo.definido()) {
            return null;
        }
        return calendario.vencimiento(desde, plazo.getCantidad(), plazo.getUnidad());
    }

    private Instant ahora() {
        return reloj.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static ExpedienteResumen resumen(Expediente e) {
        return new ExpedienteResumen(e.getId(), e.getCodigo(), e.getTipoTramite().getCodigo(),
                e.getEstado().getCodigo(), e.cerrado(), e.getSolicitanteId(), e.getAbiertoEn(), e.getVenceEn(),
                e.getEstado().getNombre(), e.getTipoTramite().getNombre(), e.getResponsableActualId());
    }

    /**
     * La alerta previa del estado se expresa en su misma unidad: días (hábiles o calendario, aproximados a días
     * calendario) u horas. Se revisan expedientes que vencen en los próximos 30 días o ya vencieron.
     */
    @Override
    @Transactional(readOnly = true)
    public List<PlazoPorVencer> plazosPorVencer(Instant ahora) {
        var resultado = new ArrayList<PlazoPorVencer>();
        for (Expediente e : expedientes.findByCerradoEnIsNullAndVenceEnBefore(ahora.plus(java.time.Duration.ofDays(30)))) {
            var plazo = e.getEstado().getPlazo();
            int previa = plazo.getAlertaPrevia() == null ? 0 : plazo.getAlertaPrevia();
            java.time.Duration anticipacion = plazo.getUnidad() == pe.gob.dreica.sice.organizacion.UnidadPlazo.HORAS
                    ? java.time.Duration.ofHours(previa) : java.time.Duration.ofDays(previa);
            boolean vencido = e.vencido(ahora);
            if (vencido || !ahora.isBefore(e.getVenceEn().minus(anticipacion))) {
                resultado.add(new PlazoPorVencer(e.getId(), e.getCodigo(), e.getTipoTramite().getCodigo(),
                        e.getEstado().getCodigo(), e.getEstado().getNombre(), e.getVenceEn(), vencido,
                        e.getEstado().isAtiendeSolicitante(), e.getSolicitanteId(), e.getResponsableActualId()));
            }
        }
        return resultado;
    }

    public record ItemChecklist(String codigo, String nombre, String descripcion, boolean obligatorio,
            boolean cumplido, String servicioVerificacion) {
    }

    public record EvaluacionTransicion(Transicion transicion, boolean habilitada, String motivo) {
        static EvaluacionTransicion bloqueada(Transicion t, String motivo) {
            return new EvaluacionTransicion(t, false, motivo);
        }
    }
}
