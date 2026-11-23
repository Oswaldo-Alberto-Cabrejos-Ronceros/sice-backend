package pe.gob.dreica.sice.nombramiento.infraestructura;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioAdjudicacion;

/** Vence reservas y turnos, y abre los turnos siguientes. Con varias réplicas se usaría ShedLock o similar. */
@Component
class TareaVencimientos {

    private static final Logger log = LoggerFactory.getLogger(TareaVencimientos.class);
    private final ServicioAdjudicacion adjudicacion;

    TareaVencimientos(ServicioAdjudicacion adjudicacion) {
        this.adjudicacion = adjudicacion;
    }

    @Scheduled(fixedDelayString = "${sice.nombramiento.intervalo-vencimientos:5s}", initialDelayString = "10s")
    void ejecutar() {
        try {
            adjudicacion.procesarVencimientos();
        } catch (RuntimeException e) {
            log.warn("No se pudieron procesar los vencimientos: {}", e.getMessage());
        }
    }
}
