package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.pdf.GeneradorPdf;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.integracion.ServicioTraslado;
import pe.gob.dreica.sice.nombramiento.EventosNombramiento.CambioAdjudicacion;
import pe.gob.dreica.sice.nombramiento.dominio.Adjudicacion;
import pe.gob.dreica.sice.nombramiento.dominio.Convocatoria;
import pe.gob.dreica.sice.nombramiento.dominio.ObservacionDocumento;
import pe.gob.dreica.sice.nombramiento.dominio.Plaza;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;
import pe.gob.dreica.sice.nombramiento.dominio.ReglasElegibilidad;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioAdjudicaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioConvocatorias;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioObservaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioOrdenes;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPlazas;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioReservas;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioResoluciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioTurnos;
import pe.gob.dreica.sice.nombramiento.dominio.ReservaPlaza;
import pe.gob.dreica.sice.nombramiento.dominio.TurnoAdjudicacion;
import pe.gob.dreica.sice.nombramiento.dominio.TurnoAdjudicacion.Modalidad;
import pe.gob.dreica.sice.organizacion.DirectorioUnidades;
import pe.gob.dreica.sice.tramite.MotorTramites;

/**
 * N-13 a N-16: sala de adjudicación. Varios turnos pueden correr a la vez sobre las mismas plazas, por eso la
 * reserva es atómica: bloqueo pesimista sin espera sobre la plaza, versión optimista y un índice único parcial
 * en la base de datos (plaza adjudicada una sola vez). La reserva vence si no se confirma a tiempo.
 */
@Service
public class ServicioAdjudicacion {

    private final RepositorioConvocatorias convocatorias;
    private final RepositorioPlazas plazas;
    private final RepositorioTurnos turnos;
    private final RepositorioReservas reservas;
    private final RepositorioAdjudicaciones adjudicaciones;
    private final RepositorioObservaciones observaciones;
    private final RepositorioOrdenes ordenes;
    private final RepositorioResoluciones resoluciones;
    private final ServicioTraslado traslado;
    private final ServicioFirmas firmas;
    private final MotorTramites motor;
    private final GestorDocumentos documentos;
    private final GeneradorPdf pdf;
    private final DirectorioUnidades unidades;
    private final ServicioMeritos meritos;
    private final Soporte soporte;

    public ServicioAdjudicacion(RepositorioConvocatorias convocatorias, RepositorioPlazas plazas, RepositorioTurnos turnos,
            RepositorioReservas reservas, RepositorioAdjudicaciones adjudicaciones, RepositorioObservaciones observaciones,
            RepositorioOrdenes ordenes, RepositorioResoluciones resoluciones, ServicioTraslado traslado,
            ServicioFirmas firmas, MotorTramites motor, GestorDocumentos documentos, GeneradorPdf pdf,
            DirectorioUnidades unidades, ServicioMeritos meritos, Soporte soporte) {
        this.convocatorias = convocatorias;
        this.plazas = plazas;
        this.turnos = turnos;
        this.reservas = reservas;
        this.adjudicaciones = adjudicaciones;
        this.observaciones = observaciones;
        this.ordenes = ordenes;
        this.resoluciones = resoluciones;
        this.traslado = traslado;
        this.firmas = firmas;
        this.motor = motor;
        this.documentos = documentos;
        this.pdf = pdf;
        this.unidades = unidades;
        this.meritos = meritos;
        this.soporte = soporte;
    }

    // --------------------------------------------------------------- conducción

    @Transactional
    public void iniciar(UUID convocatoriaId) {
        Convocatoria c = convocatorias.bloquear(convocatoriaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Convocatoria", convocatoriaId));
        c.marcarInicioAdjudicacion(soporte.ahora());
        soporte.auditar("ADJUDICACION_INICIADA", "CONVOCATORIA", c.getCodigo(), null, Map.of("turnosSimultaneos", c.getTurnosSimultaneos()));
        avanzar(c);
    }

    /**
     * Cierra los turnos vencidos (inasistencia) y abre los siguientes según el orden de mérito, sin superar los
     * turnos simultáneos. Lo invocan la tarea programada y las acciones que liberan un turno.
     */
    @Transactional
    public void avanzar(UUID convocatoriaId) {
        convocatorias.bloquear(convocatoriaId).ifPresent(this::avanzar);
    }

    private void avanzar(Convocatoria c) {
        if (c.getFase() != Convocatoria.Fase.ADJUDICACION || c.getAdjudicacionIniciadaEn() == null) {
            return;
        }
        Instant ahora = soporte.ahora();
        boolean cambios = false;
        List<TurnoAdjudicacion> todos = turnos.findByConvocatoriaIdOrderByPuesto(c.getId());
        for (TurnoAdjudicacion t : todos) {
            if (t.vencido(ahora)) {
                cerrarSinPlaza(t, TurnoAdjudicacion.Estado.INASISTENCIA, "Inasistencia: venció el turno sin elegir plaza.");
                cambios = true;
            }
        }
        boolean hayPlazas = plazas.countByConvocatoriaIdAndEstado(c.getId(), Plaza.Estado.VACANTE) > 0
                || plazas.countByConvocatoriaIdAndEstado(c.getId(), Plaza.Estado.RESERVADA) > 0;
        long enCurso = todos.stream().filter(t -> t.getEstado() == TurnoAdjudicacion.Estado.EN_CURSO).count();
        for (TurnoAdjudicacion t : todos) {
            if (t.getEstado() != TurnoAdjudicacion.Estado.PROGRAMADO) {
                continue;
            }
            if (!hayPlazas) {
                cerrarSinPlaza(t, TurnoAdjudicacion.Estado.SIN_PLAZA, "Sin plazas vacantes disponibles.");
                cambios = true;
            } else if (enCurso < c.getTurnosSimultaneos()) {
                t.iniciar(ahora, Duration.ofMinutes(c.getDuracionTurnoMin()));
                enCurso++;
                Postulacion p = soporte.postulacion(t.getPostulacionId());
                soporte.publicar(new pe.gob.dreica.sice.notificacion.NotificacionSolicitada(p.getUsuarioId(),
                        "Su turno de adjudicación empezó: ingrese a la sala",
                        "Su turno N.° " + t.getPuesto() + " está en curso hasta las " + Soporte.FECHA_HORA.format(t.getFin())
                                + ". Ingrese a la sala de adjudicación y elija su plaza. Si no elige a tiempo se registrará su inasistencia.",
                        p.getExpedienteId(), java.util.EnumSet.allOf(pe.gob.dreica.sice.notificacion.Canal.class), "TURNO_INICIADO"));
                cambios = true;
            }
        }
        if (cambios) {
            soporte.publicar(new CambioAdjudicacion(c.getId(), "turnos"));
        }
    }

    private void cerrarSinPlaza(TurnoAdjudicacion t, TurnoAdjudicacion.Estado estado, String motivo) {
        reservas.findFirstByPostulacionIdAndEstado(t.getPostulacionId(), ReservaPlaza.Estado.ACTIVA).ifPresent(r -> {
            r.cerrar(ReservaPlaza.Estado.LIBERADA);
            plazas.findById(r.getPlazaId()).ifPresent(Plaza::liberar);
        });
        t.terminar(estado, soporte.ahora());
        Postulacion p = soporte.postulacion(t.getPostulacionId());
        motor.ejecutarTransicionSistema(p.getExpedienteId(), Nombramiento.Accion.REGISTRAR_SIN_PLAZA, motivo,
                Map.of("turno", t.getPuesto(), "resultado", estado.name()));
    }

    /** Tarea periódica: reservas vencidas, turnos vencidos y observaciones fuera de plazo. */
    @Transactional
    public void procesarVencimientos() {
        Instant ahora = soporte.ahora();
        for (ReservaPlaza r : reservas.findByEstadoAndExpiraEnBefore(ReservaPlaza.Estado.ACTIVA, ahora)) {
            r.cerrar(ReservaPlaza.Estado.EXPIRADA);
            plazas.findById(r.getPlazaId()).ifPresent(plaza -> {
                plaza.liberar();
                soporte.publicar(new CambioAdjudicacion(plaza.getConvocatoriaId(), "plazas"));
            });
            soporte.auditar("RESERVA_EXPIRADA", "PLAZA", r.getPlazaId().toString(), null, Map.of("reserva", r.getId().toString()));
        }
        for (ObservacionDocumento o : observaciones.findByEstadoAndPlazoHastaBefore(ObservacionDocumento.Estado.ABIERTA, ahora)) {
            o.vencer();
        }
        for (Convocatoria c : convocatorias.findByFase(Convocatoria.Fase.ADJUDICACION)) {
            avanzar(c.getId());
        }
    }

    // --------------------------------------------------------------- sala

    @Transactional(readOnly = true)
    public List<PlazaElegible> plazasElegibles(UUID postulacionId, UsuarioActual actor) {
        Postulacion p = soporte.postulacionVisible(postulacionId, actor, Nombramiento.Permiso.ASISTIDA);
        Convocatoria c = soporte.convocatoria(p.getConvocatoriaId());
        var resultado = new ArrayList<PlazaElegible>();
        for (Plaza plaza : plazas.findByConvocatoriaIdAndEstado(c.getId(), Plaza.Estado.VACANTE)) {
            if (!ReglasElegibilidad.cumpleRequisitos(p, plaza)) {
                continue;
            }
            int minutos = minutos(p, plaza);
            if (ReglasElegibilidad.dentroDelRango(minutos, c.getTrasladoMin(), c.getTrasladoMax())) {
                resultado.add(PlazaElegible.de(plaza, minutos));
            }
        }
        resultado.sort(Comparator.comparingInt(PlazaElegible::minutosTraslado));
        return resultado;
    }

    @Transactional
    public ReservaPlaza reservar(UUID postulacionId, UUID plazaId, UsuarioActual actor) {
        Postulacion p = soporte.postulacionVisible(postulacionId, actor, Nombramiento.Permiso.ASISTIDA);
        Convocatoria c = soporte.convocatoria(p.getConvocatoriaId());
        Instant ahora = soporte.ahora();
        TurnoAdjudicacion turno = turnoEnCurso(p, ahora);
        if (reservas.findFirstByPostulacionIdAndEstado(p.getId(), ReservaPlaza.Estado.ACTIVA).filter(r -> r.vigente(ahora)).isPresent()) {
            throw new ConflictoException("reserva-existente", "Ya tiene una plaza reservada: confírmela o libérela.");
        }
        // FOR UPDATE NOWAIT: si otro docente la está reservando en este instante, falla sin esperar (409).
        Plaza plaza = plazas.bloquear(plazaId).orElseThrow(() -> new RecursoNoEncontradoException("Plaza", plazaId));
        if (!plaza.getConvocatoriaId().equals(c.getId()) || !ReglasElegibilidad.cumpleRequisitos(p, plaza)) {
            throw new ReglaNegocioException("plaza-no-elegible", "La plaza no corresponde a su perfil de postulación.");
        }
        int minutos = minutos(p, plaza);
        if (!ReglasElegibilidad.dentroDelRango(minutos, c.getTrasladoMin(), c.getTrasladoMax())) {
            throw new ReglaNegocioException("fuera-de-rango", "La plaza está fuera del rango de traslado permitido.");
        }
        plaza.reservar();
        Modalidad modalidad = p.getUsuarioId().equals(actor.id()) ? Modalidad.EN_LINEA : Modalidad.ASISTIDA;
        turno.registrarModalidad(modalidad, modalidad == Modalidad.ASISTIDA ? actor.id() : null);
        Instant expira = ahora.plusSeconds(c.getTiempoConfirmacionSeg());
        var reserva = reservas.save(new ReservaPlaza(plaza.getId(), p.getId(), turno.getId(), ahora, expira, modalidad, actor.id()));
        soporte.auditar("PLAZA_RESERVADA", "PLAZA", plaza.getCodigoPlaza(), p.getExpedienteId(),
                Map.of("modalidad", modalidad.name(), "expiraEn", expira.toString(), "minutosTraslado", minutos));
        soporte.publicar(new CambioAdjudicacion(c.getId(), "plazas"));
        return reserva;
    }

    @Transactional
    public Adjudicacion confirmar(UUID reservaId, UsuarioActual actor) {
        ReservaPlaza r = reservas.bloquear(reservaId).orElseThrow(() -> new RecursoNoEncontradoException("Reserva", reservaId));
        Postulacion p = soporte.postulacionVisible(r.getPostulacionId(), actor, Nombramiento.Permiso.ASISTIDA);
        Instant ahora = soporte.ahora();
        if (!r.vigente(ahora)) {
            throw new ConflictoException("reserva-vencida", "La reserva venció y la plaza volvió a la lista. Elija nuevamente.");
        }
        Plaza plaza = plazas.findById(r.getPlazaId()).orElseThrow();
        plaza.adjudicar();
        r.cerrar(ReservaPlaza.Estado.CONFIRMADA);
        TurnoAdjudicacion turno = turnos.findById(r.getTurnoId()).orElseThrow();
        turno.terminar(TurnoAdjudicacion.Estado.ADJUDICADO, ahora);
        var adjudicacion = adjudicaciones.saveAndFlush(new Adjudicacion(p.getConvocatoriaId(), plaza.getId(), p.getId(), ahora,
                minutos(p, plaza), r.getModalidad(), r.getModalidad() == Modalidad.ASISTIDA ? actor.id() : null));
        soporte.auditar("PLAZA_ADJUDICADA", "PLAZA", plaza.getCodigoPlaza(), p.getExpedienteId(),
                Map.of("institucion", plaza.getInstitucion().getCodigoModular(), "modalidad", r.getModalidad().name()));
        soporte.publicar(new CambioAdjudicacion(p.getConvocatoriaId(), "plazas"));
        avanzar(p.getConvocatoriaId());
        return adjudicacion;
    }

    @Transactional
    public void liberar(UUID reservaId, UsuarioActual actor) {
        ReservaPlaza r = reservas.bloquear(reservaId).orElseThrow(() -> new RecursoNoEncontradoException("Reserva", reservaId));
        Postulacion p = soporte.postulacionVisible(r.getPostulacionId(), actor, Nombramiento.Permiso.ASISTIDA);
        if (r.getEstado() != ReservaPlaza.Estado.ACTIVA) {
            return;
        }
        r.cerrar(ReservaPlaza.Estado.LIBERADA);
        plazas.findById(r.getPlazaId()).ifPresent(Plaza::liberar);
        soporte.auditar("RESERVA_LIBERADA", "PLAZA", r.getPlazaId().toString(), p.getExpedienteId(), Map.of());
        soporte.publicar(new CambioAdjudicacion(p.getConvocatoriaId(), "plazas"));
    }

    /** El docente declara que ninguna plaza elegible le conviene: cierra su turno sin plaza. */
    @Transactional
    public void terminarSinPlaza(UUID postulacionId, UsuarioActual actor) {
        Postulacion p = soporte.postulacionVisible(postulacionId, actor, Nombramiento.Permiso.ASISTIDA);
        TurnoAdjudicacion turno = turnoEnCurso(p, soporte.ahora());
        cerrarSinPlaza(turno, TurnoAdjudicacion.Estado.SIN_PLAZA, "El docente no eligió plaza.");
        avanzar(p.getConvocatoriaId());
    }

    /** E5: firma del acta (código del docente, o conformidad presencial registrada por el operador). */
    @Transactional
    public Adjudicacion firmarActa(UUID adjudicacionId, String codigo, boolean conformidadPresencial, UsuarioActual actor) {
        Adjudicacion a = adjudicaciones.findById(adjudicacionId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Adjudicación", adjudicacionId));
        Postulacion p = soporte.postulacionVisible(a.getPostulacionId(), actor, Nombramiento.Permiso.ASISTIDA);
        boolean esDocente = p.getUsuarioId().equals(actor.id());
        if (esDocente) {
            firmas.exigir(actor, Nombramiento.Proposito.ACTA, codigo);
        } else if (!conformidadPresencial) {
            throw new ReglaNegocioException("sin-conformidad", "Registre la conformidad presencial del docente.");
        }
        Plaza plaza = plazas.findById(a.getPlazaId()).orElseThrow();
        Convocatoria c = soporte.convocatoria(p.getConvocatoriaId());
        String numero = "ACTA-ADJ-%d-%06d".formatted(c.getAnio(), resoluciones.siguienteNumeroActa());
        var orden = ordenes.findByCuadroIdAndPostulacionId(meritos.vigente(c.getId(),
                pe.gob.dreica.sice.nombramiento.dominio.CuadroMeritos.Tipo.DEFINITIVO).getId(), p.getId()).orElseThrow();
        Map<String, Object> v = new HashMap<>();
        v.put("numero", numero);
        v.put("convocatoria", c.getNombre());
        v.put("postulante", p.nombreCompleto());
        v.put("dni", p.getDni());
        v.put("puesto", orden.getPuesto());
        v.put("puntaje", orden.getPuntajeTotal().toPlainString());
        v.put("plaza", plaza.getCodigoPlaza());
        v.put("institucion", plaza.getInstitucion().getNombre() + " (" + plaza.getInstitucion().getCodigoModular() + ")");
        v.put("distrito", plaza.getInstitucion().getDistrito());
        v.put("ugel", unidades.porId(plaza.getInstitucion().getUgelId()).map(DirectorioUnidades.UnidadResumen::nombre).orElse("-"));
        v.put("cargo", plaza.getEspecialidad() + " · " + plaza.getNivel());
        v.put("minutos", a.getTiempoTrasladoMin());
        v.put("modalidad", a.getModalidad() == Modalidad.ASISTIDA ? "Asistida en sede" : "En línea");
        v.put("fecha", Soporte.FECHA_HORA.format(soporte.ahora()));
        v.put("firmaDocente", esDocente ? "Firmado electrónicamente con código enviado al celular" : "Conformidad presencial registrada por el operador");
        byte[] contenido = pdf.generar("acta-adjudicacion", v);
        var version = documentos.registrarGenerado(p.getExpedienteId(), Nombramiento.Generado.ACTA_ADJUDICACION,
                numero + ".pdf", contenido, actor.id());
        a.registrarActa(numero, version.versionId(), version.sha256(), soporte.ahora(), !esDocente);
        motor.ejecutarTransicionSistema(p.getExpedienteId(), Nombramiento.Accion.ADJUDICAR, "Acta " + numero,
                Map.of("acta", numero, "sha256Acta", version.sha256(), "plaza", plaza.getCodigoPlaza(),
                        "modalidad", a.getModalidad().name()));
        return a;
    }

    // --------------------------------------------------------------- consultas

    public TurnoAdjudicacion turno(UUID postulacionId) {
        return turnos.findByPostulacionId(postulacionId).orElse(null);
    }

    public ReservaPlaza reservaActiva(UUID postulacionId) {
        Instant ahora = soporte.ahora();
        return reservas.findFirstByPostulacionIdAndEstado(postulacionId, ReservaPlaza.Estado.ACTIVA)
                .filter(r -> r.vigente(ahora)).orElse(null);
    }

    private TurnoAdjudicacion turnoEnCurso(Postulacion p, Instant ahora) {
        TurnoAdjudicacion t = turnos.findByPostulacionId(p.getId())
                .orElseThrow(() -> new ConflictoException("sin-turno", "No tiene turno de adjudicación."));
        if (!t.enCurso(ahora)) {
            throw new ConflictoException("turno-no-activo", "Su turno no está en curso (estado: " + t.getEstado() + ").");
        }
        return t;
    }

    private int minutos(Postulacion p, Plaza plaza) {
        return traslado.minutos(p.ubicacion(), plaza.getInstitucion().ubicacion(), plaza.getInstitucion().isZonaRural());
    }

    public record PlazaElegible(UUID plazaId, String codigoPlaza, String institucion, String codigoModular,
            String distrito, String nivel, String especialidad, List<String> tipos, int minutosTraslado) {
        static PlazaElegible de(Plaza p, int minutos) {
            return new PlazaElegible(p.getId(), p.getCodigoPlaza(), p.getInstitucion().getNombre(),
                    p.getInstitucion().getCodigoModular(), p.getInstitucion().getDistrito(), p.getNivel(),
                    p.getEspecialidad(), List.copyOf(p.tiposPlaza()), minutos);
        }
    }
}
