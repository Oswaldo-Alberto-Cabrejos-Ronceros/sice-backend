package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.math.BigDecimal;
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
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.nombramiento.EventosNombramiento.VerificacionSolicitada;
import pe.gob.dreica.sice.nombramiento.dominio.Alerta;
import pe.gob.dreica.sice.nombramiento.dominio.ObservacionDocumento;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioAlertas;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioObservaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPostulaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioVinculos;
import pe.gob.dreica.sice.nombramiento.dominio.VerificacionDocumento;
import pe.gob.dreica.sice.nombramiento.dominio.VerificacionDocumento.Semaforo;
import pe.gob.dreica.sice.nombramiento.dominio.VinculoDeclarado;
import pe.gob.dreica.sice.tramite.MotorTramites;

/** N-08 y N-09 (lado del Comité): revisión por excepción, alertas, observaciones con plazo y decisión (E4). */
@Service
public class ServicioEvaluacion {

    private final RepositorioPostulaciones postulaciones;
    private final RepositorioAlertas alertas;
    private final RepositorioObservaciones observaciones;
    private final RepositorioVinculos vinculos;
    private final ServicioVerificacion verificacion;
    private final MotorTramites motor;
    private final Soporte soporte;

    public ServicioEvaluacion(RepositorioPostulaciones postulaciones, RepositorioAlertas alertas,
            RepositorioObservaciones observaciones, RepositorioVinculos vinculos, ServicioVerificacion verificacion,
            MotorTramites motor, Soporte soporte) {
        this.postulaciones = postulaciones;
        this.alertas = alertas;
        this.observaciones = observaciones;
        this.vinculos = vinculos;
        this.verificacion = verificacion;
        this.motor = motor;
        this.soporte = soporte;
    }

    /** Bandeja ordenada por prioridad: alertas altas, documentos en rojo, en amarillo, luego antigüedad. */
    @Transactional(readOnly = true)
    public List<FilaBandeja> bandeja(UUID convocatoriaId, boolean soloExcepciones) {
        return postulaciones.findByConvocatoriaIdAndEstadoExpedienteIn(convocatoriaId,
                        List.of(Nombramiento.Estado.EN_VERIFICACION, Nombramiento.Estado.OBSERVADO, Nombramiento.Estado.VERIFICADO,
                                Nombramiento.Estado.NO_APTO))
                .stream()
                .map(this::fila)
                .filter(f -> !soloExcepciones || f.requiereRevision())
                .sorted(Comparator.comparing(FilaBandeja::cerrada)
                        .thenComparing(FilaBandeja::alertasAltas, Comparator.reverseOrder())
                        .thenComparing(FilaBandeja::rojos, Comparator.reverseOrder())
                        .thenComparing(FilaBandeja::amarillos, Comparator.reverseOrder())
                        .thenComparing(FilaBandeja::inscritoEn))
                .toList();
    }

    private FilaBandeja fila(Postulacion p) {
        var semaforo = verificacion.vigentes(p.getId()).values();
        var pendientes = alertas.findByPostulacionIdOrderByCreadaEnDesc(p.getId()).stream()
                .filter(a -> a.getEstado() == Alerta.Estado.PENDIENTE).toList();
        boolean cerrada = Nombramiento.Estado.VERIFICADO.equals(p.getEstadoExpediente())
                || Nombramiento.Estado.NO_APTO.equals(p.getEstadoExpediente());
        return new FilaBandeja(p.getId(), p.getCodigoExpediente(), p.nombreCompleto(), p.getEspecialidad(),
                p.getEstadoExpediente(), p.getVerificacionEstado().name(),
                pendientes.stream().filter(a -> a.getSeveridad() == Alerta.Severidad.ALTA).count(), pendientes.size(),
                contar(semaforo, Semaforo.ROJO), contar(semaforo, Semaforo.AMARILLO), contar(semaforo, Semaforo.GRIS),
                contar(semaforo, Semaforo.VERDE), cerrada, p.getInscritoEn());
    }

    private static long contar(java.util.Collection<VerificacionDocumento> v, Semaforo s) {
        return v.stream().filter(x -> x.getResultado() == s).count();
    }

    @Transactional(readOnly = true)
    public List<Alerta> alertas(UUID postulacionId) {
        return alertas.findByPostulacionIdOrderByCreadaEnDesc(postulacionId);
    }

    @Transactional(readOnly = true)
    public List<ObservacionDocumento> observaciones(UUID postulacionId) {
        return observaciones.findByPostulacionIdOrderByCreadaEn(postulacionId);
    }

    @Transactional
    public Alerta decidirAlerta(UUID alertaId, boolean confirmar, String motivo, UsuarioActual actor) {
        Alerta a = alertas.findById(alertaId).orElseThrow(() -> new RecursoNoEncontradoException("Alerta", alertaId));
        a.decidir(confirmar, motivo, actor.id(), soporte.ahora());
        Postulacion p = soporte.postulacion(a.getPostulacionId());
        soporte.auditar(confirmar ? "ALERTA_CONFIRMADA" : "ALERTA_DESCARTADA", "ALERTA", a.getId().toString(),
                p.getExpedienteId(), Map.of("tipo", a.getTipo().name(), "motivo", motivo));
        return a;
    }

    @Transactional
    public ObservacionDocumento agregarObservacion(UUID postulacionId, String requisito, String descripcion,
            UsuarioActual actor) {
        Postulacion p = soporte.postulacion(postulacionId);
        if (!Nombramiento.Estado.EN_VERIFICACION.equals(p.getEstadoExpediente())) {
            throw new ConflictoException("etapa-incorrecta", "Solo se observan expedientes en verificación.");
        }
        if (!Nombramiento.Requisito.TODOS.contains(requisito)) {
            throw new ReglaNegocioException("requisito-desconocido", "Requisito desconocido: " + requisito);
        }
        return observaciones.save(new ObservacionDocumento(postulacionId, requisito, descripcion, actor.id(), soporte.ahora()));
    }

    @Transactional
    public void eliminarObservacion(UUID observacionId) {
        var o = observaciones.findById(observacionId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Observación", observacionId));
        if (o.getEstado() != ObservacionDocumento.Estado.BORRADOR) {
            throw new ConflictoException("observacion-notificada", "La observación ya fue notificada.");
        }
        observaciones.delete(o);
    }

    /** Notifica las observaciones en borrador con el plazo del estado OBSERVADO (días hábiles). */
    @Transactional
    public void observar(UUID postulacionId, String comentario) {
        Postulacion p = soporte.postulacion(postulacionId);
        var borradores = observaciones.findByPostulacionIdAndEstado(postulacionId, ObservacionDocumento.Estado.BORRADOR);
        Map<String, Object> detalle = new HashMap<>();
        borradores.forEach(o -> detalle.put(o.getRequisitoCodigo(), o.getDescripcion()));
        var resultado = motor.ejecutarTransicion(p.getExpedienteId(), Nombramiento.Accion.OBSERVAR, comentario,
                Map.of("observaciones", detalle));
        borradores.forEach(o -> o.abrir(soporte.ahora(), resultado.venceEn()));
    }

    /** E4 conforme: decisión humana con motivo y puntaje de la evaluación del expediente (formación y experiencia). */
    @Transactional
    public void declararConforme(UUID postulacionId, BigDecimal puntajeExpediente, String motivo) {
        Postulacion p = soporte.postulacion(postulacionId);
        p.registrarPuntajeExpediente(puntajeExpediente);
        motor.ejecutarTransicion(p.getExpedienteId(), Nombramiento.Accion.DECLARAR_CONFORME, motivo,
                Map.of("decision", "CONFORME", "motivo", motivo, "puntajeExpediente", puntajeExpediente));
    }

    @Transactional
    public void declararNoApto(UUID postulacionId, String motivo) {
        Postulacion p = soporte.postulacion(postulacionId);
        motor.ejecutarTransicion(p.getExpedienteId(), Nombramiento.Accion.DECLARAR_NO_APTO, motivo,
                Map.of("decision", "NO_APTO", "motivo", motivo));
    }

    @Transactional
    public void reverificar(UUID postulacionId) {
        Postulacion p = soporte.postulacion(postulacionId);
        p.verificacion(Postulacion.EstadoVerificacion.PENDIENTE, soporte.ahora());
        soporte.publicar(new VerificacionSolicitada(p.getId(), Nombramiento.Requisito.TODOS));
    }

    @Transactional
    public VinculoDeclarado declararVinculo(String dni, String apellidos, String parentesco, UsuarioActual actor) {
        var v = vinculos.save(new VinculoDeclarado(actor.id(), dni, apellidos, parentesco, soporte.ahora()));
        soporte.auditar("VINCULO_DECLARADO", "COMITE", actor.id().toString(), null,
                Map.of("parentesco", parentesco, "porDni", dni != null && !dni.isBlank()));
        return v;
    }

    @Transactional(readOnly = true)
    public List<VinculoDeclarado> misVinculos(UsuarioActual actor) {
        return vinculos.findByMiembroIdOrderByDeclaradoEnDesc(actor.id());
    }

    public record FilaBandeja(UUID postulacionId, String codigo, String postulante, String especialidad, String estado,
            String verificacion, long alertasAltas, long alertasPendientes, long rojos, long amarillos, long grises,
            long verdes, boolean cerrada, java.time.Instant inscritoEn) {

        public boolean requiereRevision() {
            return !cerrada && (alertasPendientes > 0 || rojos > 0 || amarillos > 0 || grises > 0);
        }
    }
}
