package pe.gob.dreica.sice.notificacion;

import java.util.Map;
import java.util.UUID;

import pe.gob.dreica.sice.compartido.evento.EventoAuditable;

/**
 * La notificación electrónica surte efecto cuando queda depositada en la casilla y su lectura constituye acuse
 * (TUO de la Ley 27444, art. 20): ambos hechos quedan en la bitácora con hash del contenido.
 */
public final class EventosNotificacion {

    private EventosNotificacion() {
    }

    public record NotificacionDepositada(UUID notificacionId, UUID destinatarioId, UUID expedienteId, String tipo,
            String canales, String sha256Contenido) implements EventoAuditable {
        public String accion() { return "NOTIFICACION_DEPOSITADA"; }
        public String tipoRecurso() { return "NOTIFICACION"; }
        public String recursoId() { return notificacionId.toString(); }
        public UUID actorId() { return null; }
        public Map<String, Object> datos() {
            return Map.of("tipo", tipo, "canales", canales, "sha256", sha256Contenido, "destinatario", destinatarioId.toString());
        }
    }

    public record NotificacionLeida(UUID notificacionId, UUID destinatarioId, UUID expedienteId) implements EventoAuditable {
        public String accion() { return "NOTIFICACION_LEIDA"; }
        public String tipoRecurso() { return "NOTIFICACION"; }
        public String recursoId() { return notificacionId.toString(); }
        public UUID actorId() { return destinatarioId; }
    }
}
