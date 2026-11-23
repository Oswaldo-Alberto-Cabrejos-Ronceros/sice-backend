package pe.gob.dreica.sice.notificacion.aplicacion;

import java.time.Clock;
import java.util.Map;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.notificacion.dominio.RecordatorioEnviado;
import pe.gob.dreica.sice.notificacion.dominio.RepositorioRecordatorios;
import pe.gob.dreica.sice.tramite.MotorTramites;

/**
 * P-14: recordatorio antes de que venza un plazo (según la alerta previa del estado) y aviso al vencer.
 * El plazo del ciudadano (subsanar, presentar) se le avisa a él; el del personal, al responsable asignado.
 */
@Service
public class ServicioRecordatorios {

    private final MotorTramites motor;
    private final ServicioNotificaciones notificaciones;
    private final RepositorioRecordatorios enviados;
    private final Clock reloj;

    public ServicioRecordatorios(MotorTramites motor, ServicioNotificaciones notificaciones, RepositorioRecordatorios enviados,
            Clock reloj) {
        this.motor = motor;
        this.notificaciones = notificaciones;
        this.enviados = enviados;
        this.reloj = reloj;
    }

    @Scheduled(fixedDelayString = "${sice.notificaciones.intervalo-recordatorios:15m}", initialDelayString = "30s")
    void programado() {
        procesar();
        notificaciones.reintentarFallidas();
    }

    @Transactional
    public int procesar() {
        int enviadosAhora = 0;
        for (var p : motor.plazosPorVencer(reloj.instant())) {
            String tipo = p.vencido() ? "VENCIDO" : "RECORDATORIO";
            var destinatario = p.atiendeSolicitante() ? p.solicitanteId() : p.responsableId();
            if (destinatario == null || enviados.existsByExpedienteIdAndEstadoAndVenceEnAndTipo(p.expedienteId(), p.estado(), p.venceEn(), tipo)) {
                continue;
            }
            var plantilla = notificaciones.plantilla(p.tipoTramite(), tipo);
            if (plantilla.isEmpty()) {
                continue;
            }
            enviados.save(new RecordatorioEnviado(p.expedienteId(), p.estado(), p.venceEn(), tipo, reloj.instant()));
            notificaciones.notificarConPlantilla(plantilla.get(), destinatario, p.expedienteId(), Map.of(
                    "codigo", p.codigo(), "estado", p.estadoNombre(), "venceEn", notificaciones.fecha(p.venceEn()),
                    "tramite", p.tipoTramite(), "comentario", ""));
            enviadosAhora++;
        }
        return enviadosAhora;
    }
}
