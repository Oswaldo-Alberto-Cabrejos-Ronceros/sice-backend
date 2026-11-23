package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.hash.Hashes;
import pe.gob.dreica.sice.compartido.json.JsonCanonico;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.nombramiento.dominio.CalculadoraPuntaje;
import pe.gob.dreica.sice.nombramiento.dominio.Convocatoria;
import pe.gob.dreica.sice.nombramiento.dominio.CuadroMeritos;
import pe.gob.dreica.sice.nombramiento.dominio.OrdenMerito;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;
import pe.gob.dreica.sice.nombramiento.dominio.Reclamo;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioCuadros;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioOrdenes;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPostulaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioReclamos;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioTurnos;
import pe.gob.dreica.sice.nombramiento.dominio.TurnoAdjudicacion;
import pe.gob.dreica.sice.organizacion.CalendarioHabil;
import pe.gob.dreica.sice.tramite.MotorTramites;

/** N-10 a N-12: cuadro de méritos preliminar y definitivo, reclamos en línea y cronograma de turnos. */
@Service
public class ServicioMeritos {

    private final RepositorioPostulaciones postulaciones;
    private final RepositorioCuadros cuadros;
    private final RepositorioOrdenes ordenes;
    private final RepositorioReclamos reclamos;
    private final RepositorioTurnos turnos;
    private final MotorTramites motor;
    private final CalendarioHabil calendario;
    private final Soporte soporte;

    public ServicioMeritos(RepositorioPostulaciones postulaciones, RepositorioCuadros cuadros, RepositorioOrdenes ordenes,
            RepositorioReclamos reclamos, RepositorioTurnos turnos, MotorTramites motor, CalendarioHabil calendario,
            Soporte soporte) {
        this.postulaciones = postulaciones;
        this.cuadros = cuadros;
        this.ordenes = ordenes;
        this.reclamos = reclamos;
        this.turnos = turnos;
        this.motor = motor;
        this.calendario = calendario;
        this.soporte = soporte;
    }

    @Transactional
    public CuadroMeritos publicarPreliminar(UUID convocatoriaId, UsuarioActual actor) {
        Convocatoria c = soporte.convocatoria(convocatoriaId);
        c.exigirFase(Convocatoria.Fase.EVALUACION);
        long enProceso = postulaciones.findByConvocatoriaIdAndEstadoExpedienteIn(convocatoriaId,
                List.of(Nombramiento.Estado.EN_VERIFICACION, Nombramiento.Estado.OBSERVADO)).size();
        if (enProceso > 0) {
            throw new ConflictoException("verificacion-pendiente", "Quedan " + enProceso + " expedientes por decidir.");
        }
        for (Postulacion p : postulaciones.findByConvocatoriaIdAndEstadoExpedienteIn(convocatoriaId,
                List.of(Nombramiento.Estado.EXPEDIENTE_HABILITADO))) {
            motor.ejecutarTransicionSistema(p.getExpedienteId(), Nombramiento.Accion.DECLARAR_NO_PRESENTADO,
                    "No presentó su expediente dentro del plazo.");
        }
        CuadroMeritos cuadro = publicar(c, CuadroMeritos.Tipo.PRELIMINAR, actor);
        c.abrirReclamos(calendario.vencimiento(soporte.ahora(), c.getPlazoReclamosCantidad(), c.getPlazoReclamosUnidad()));
        return cuadro;
    }

    @Transactional
    public Reclamo presentarReclamo(UUID postulacionId, String fundamento, UsuarioActual actor) {
        Postulacion p = soporte.postulacionPropia(postulacionId, actor);
        Convocatoria c = soporte.convocatoria(p.getConvocatoriaId());
        c.exigirFase(Convocatoria.Fase.RECLAMOS);
        if (!soporte.ahora().isBefore(c.getReclamosHasta())) {
            throw new ConflictoException("plazo-vencido", "El plazo para presentar reclamos ya venció.");
        }
        CuadroMeritos cuadro = vigente(c.getId(), CuadroMeritos.Tipo.PRELIMINAR);
        if (ordenes.findByCuadroIdAndPostulacionId(cuadro.getId(), postulacionId).isEmpty()) {
            throw new ReglaNegocioException("fuera-del-cuadro", "Solo reclaman los postulantes del cuadro preliminar.");
        }
        if (reclamos.existsByPostulacionIdAndCuadroId(postulacionId, cuadro.getId())) {
            throw new ConflictoException("reclamo-duplicado", "Ya presentó un reclamo sobre este cuadro.");
        }
        Reclamo r = reclamos.save(new Reclamo(postulacionId, cuadro.getId(), fundamento, soporte.ahora()));
        soporte.auditar("RECLAMO_PRESENTADO", "RECLAMO", r.getId().toString(), p.getExpedienteId(), Map.of());
        return r;
    }

    @Transactional
    public Reclamo resolverReclamo(UUID reclamoId, boolean fundado, String respuesta, BigDecimal puntajeCorregido,
            UsuarioActual actor) {
        Reclamo r = reclamos.findById(reclamoId).orElseThrow(() -> new RecursoNoEncontradoException("Reclamo", reclamoId));
        r.resolver(fundado, respuesta, puntajeCorregido, actor.id(), soporte.ahora());
        Postulacion p = soporte.postulacion(r.getPostulacionId());
        if (fundado && puntajeCorregido != null) {
            p.registrarPuntajeExpediente(puntajeCorregido);
        }
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("resultado", r.getEstado().name());
        datos.put("fundamento", respuesta);
        if (puntajeCorregido != null && fundado) {
            datos.put("puntajeExpedienteCorregido", puntajeCorregido);
        }
        soporte.auditar("RECLAMO_RESUELTO", "RECLAMO", r.getId().toString(), p.getExpedienteId(), datos);
        return r;
    }

    /** Publica el definitivo, habilita la adjudicación y genera el cronograma de turnos por orden de mérito. */
    @Transactional
    public CuadroMeritos publicarDefinitivo(UUID convocatoriaId, UsuarioActual actor) {
        Convocatoria c = soporte.convocatoria(convocatoriaId);
        c.exigirFase(Convocatoria.Fase.RECLAMOS);
        if (soporte.ahora().isBefore(c.getReclamosHasta())) {
            throw new ConflictoException("plazo-reclamos", "El plazo de reclamos vence el "
                    + Soporte.FECHA_HORA.format(c.getReclamosHasta()) + ".");
        }
        CuadroMeritos preliminar = vigente(c.getId(), CuadroMeritos.Tipo.PRELIMINAR);
        long pendientes = reclamos.countByCuadroIdAndEstado(preliminar.getId(), Reclamo.Estado.PENDIENTE);
        if (pendientes > 0) {
            throw new ConflictoException("reclamos-pendientes", "Hay " + pendientes + " reclamo(s) sin resolver.");
        }
        CuadroMeritos definitivo = publicar(c, CuadroMeritos.Tipo.DEFINITIVO, actor);
        Instant inicio = c.getInicioAdjudicacion() != null && c.getInicioAdjudicacion().isAfter(soporte.ahora())
                ? c.getInicioAdjudicacion() : soporte.ahora();
        Duration duracion = Duration.ofMinutes(c.getDuracionTurnoMin());
        for (OrdenMerito o : ordenes.findByCuadroIdOrderByPuesto(definitivo.getId())) {
            Postulacion p = soporte.postulacion(o.getPostulacionId());
            motor.ejecutarTransicionSistema(p.getExpedienteId(), Nombramiento.Accion.HABILITAR_ADJUDICACION,
                    "Puesto " + o.getPuesto() + " en el cuadro definitivo.");
            Instant estimado = inicio.plus(duracion.multipliedBy((o.getPuesto() - 1) / Math.max(1, c.getTurnosSimultaneos())));
            turnos.save(new TurnoAdjudicacion(c.getId(), p.getId(), o.getPuesto(), estimado));
            soporte.publicar(new pe.gob.dreica.sice.notificacion.NotificacionSolicitada(p.getUsuarioId(),
                    "Su turno de adjudicación: N.° " + o.getPuesto(),
                    "Ocupa el puesto " + o.getPuesto() + " del cuadro de méritos definitivo. Su turno de adjudicación empezará "
                            + "aproximadamente el " + Soporte.FECHA_HORA.format(estimado) + " (" + c.getDuracionTurnoMin()
                            + " minutos). Le avisaremos cuando empiece. Si no tiene internet, acuda a la sede para la adjudicación asistida.",
                    p.getExpedienteId(), java.util.EnumSet.allOf(pe.gob.dreica.sice.notificacion.Canal.class), "TURNO_PROGRAMADO"));
        }
        c.avanzarA(Convocatoria.Fase.ADJUDICACION);
        return definitivo;
    }

    private CuadroMeritos publicar(Convocatoria c, CuadroMeritos.Tipo tipo, UsuarioActual actor) {
        List<Postulacion> candidatos = postulaciones.findByConvocatoriaIdAndEstadoExpedienteIn(c.getId(),
                List.of(Nombramiento.Estado.VERIFICADO));
        if (candidatos.isEmpty()) {
            throw new ReglaNegocioException("sin-candidatos", "No hay expedientes verificados para el cuadro de méritos.");
        }
        var ordenados = new ArrayList<CalculadoraPuntaje.Candidato>();
        for (Postulacion p : candidatos) {
            var puntaje = CalculadoraPuntaje.calcular(p.getPuntajeExamen(), p.getPuntajeExpediente(), p.isDiscapacidad(),
                    p.isLicenciadoFfaa(), c.getPesoExamen(), c.getPesoExpediente(), c.getBonifDiscapacidad(), c.getBonifFfaa());
            ordenados.add(new CalculadoraPuntaje.Candidato(p, puntaje, p.getInscritoEn()));
        }
        ordenados.sort(CalculadoraPuntaje.ORDEN_MERITO);
        var filas = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < ordenados.size(); i++) {
            var cand = ordenados.get(i);
            filas.add(Map.of("puesto", i + 1, "expediente", ((Postulacion) cand.referencia()).getCodigoExpediente(),
                    "total", cand.puntaje().total().toPlainString()));
        }
        String hash = Hashes.sha256(JsonCanonico.escribir(Map.of("convocatoria", c.getCodigo(), "tipo", tipo.name(), "filas", filas)));
        CuadroMeritos cuadro = cuadros.save(new CuadroMeritos(c.getId(), tipo, soporte.ahora(), actor.id(), hash));
        for (int i = 0; i < ordenados.size(); i++) {
            var cand = ordenados.get(i);
            ordenes.save(new OrdenMerito(cuadro.getId(), ((Postulacion) cand.referencia()).getId(), i + 1, cand.puntaje()));
        }
        soporte.auditar("CUADRO_MERITOS_PUBLICADO", "CUADRO_MERITOS", cuadro.getId().toString(), null,
                Map.of("convocatoria", c.getCodigo(), "tipo", tipo.name(), "postulantes", ordenados.size(), "sha256", hash));
        return cuadro;
    }

    public CuadroMeritos vigente(UUID convocatoriaId, CuadroMeritos.Tipo tipo) {
        return cuadros.findFirstByConvocatoriaIdAndTipoOrderByPublicadoEnDesc(convocatoriaId, tipo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Cuadro de méritos " + tipo, convocatoriaId));
    }

    @Transactional(readOnly = true)
    public List<OrdenMerito> filas(UUID cuadroId) {
        return ordenes.findByCuadroIdOrderByPuesto(cuadroId);
    }

    @Transactional(readOnly = true)
    public List<Reclamo> reclamos(UUID convocatoriaId) {
        return cuadros.findFirstByConvocatoriaIdAndTipoOrderByPublicadoEnDesc(convocatoriaId, CuadroMeritos.Tipo.PRELIMINAR)
                .map(cuadro -> reclamos.findByCuadroIdOrderByPresentadoEn(cuadro.getId()))
                .orElse(List.of());
    }
}
