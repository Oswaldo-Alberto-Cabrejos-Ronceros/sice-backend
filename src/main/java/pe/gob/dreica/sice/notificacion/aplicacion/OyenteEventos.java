package pe.gob.dreica.sice.notificacion.aplicacion;

import java.util.HashMap;
import java.util.Map;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.notificacion.Canal;
import pe.gob.dreica.sice.notificacion.NotificacionSolicitada;
import pe.gob.dreica.sice.tramite.EventosTramite;
import pe.gob.dreica.sice.tramite.MotorTramites;

/**
 * Traduce eventos de negocio en notificaciones. Corre de forma asíncrona tras el commit y con el registro de
 * publicación de eventos: si el servidor cae antes de notificar, el aviso se envía al reiniciar.
 */
@Component
class OyenteEventos {

    private final ServicioNotificaciones servicio;
    private final MotorTramites motor;

    OyenteEventos(ServicioNotificaciones servicio, MotorTramites motor) {
        this.servicio = servicio;
        this.motor = motor;
    }

    /** Cada cambio de estado se avisa al solicitante: plantilla del trámite y acción, o la general. */
    @ApplicationModuleListener
    void alTransitar(EventosTramite.TransicionEjecutada e) {
        var exp = motor.obtener(e.expedienteId());
        servicio.plantilla(e.tipoTramite(), "TRANSICION:" + e.accion())
                .or(() -> servicio.plantilla(e.tipoTramite(), "TRANSICION"))
                .ifPresent(p -> servicio.notificarConPlantilla(p, exp.solicitanteId(), exp.id(), variables(exp, e.comentario())));
    }

    @ApplicationModuleListener
    void alEmitirCargo(EventosTramite.CargoEmitido e) {
        var exp = motor.obtener(e.expedienteId());
        var v = variables(exp, null);
        v.put("cargo", e.numeroRegistro());
        servicio.plantilla(exp.tipoTramite(), "CARGO_EMITIDO")
                .ifPresent(p -> servicio.notificarConPlantilla(p, exp.solicitanteId(), exp.id(), v));
    }

    /** Derivación a una persona: el destinatario recibe el aviso en su casilla. */
    @ApplicationModuleListener
    void alDerivar(EventosTramite.ExpedienteDerivado e) {
        if (e.aUsuarioId() == null) {
            return;
        }
        var exp = motor.obtener(e.expedienteId());
        var v = variables(exp, e.motivo());
        servicio.plantilla(exp.tipoTramite(), "DERIVACION")
                .ifPresent(p -> servicio.notificarConPlantilla(p, e.aUsuarioId(), exp.id(), v));
    }

    @ApplicationModuleListener
    void alSolicitar(NotificacionSolicitada n) {
        var canales = new java.util.HashSet<>(n.canales());
        canales.add(Canal.CASILLA);
        servicio.notificar(n.destinatarioId(), n.expedienteId(), n.tipo(), n.asunto(), n.cuerpo(), canales);
    }

    private Map<String, String> variables(MotorTramites.ExpedienteResumen exp, String comentario) {
        Map<String, String> v = new HashMap<>();
        v.put("codigo", exp.codigo());
        v.put("tramite", exp.tipoTramiteNombre());
        v.put("estado", exp.estadoNombre());
        v.put("comentario", comentario == null ? "" : comentario);
        v.put("venceEn", servicio.fecha(exp.venceEn()));
        return v;
    }
}
