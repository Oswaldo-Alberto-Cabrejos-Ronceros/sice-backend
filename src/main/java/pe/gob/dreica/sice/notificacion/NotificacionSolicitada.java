package pe.gob.dreica.sice.notificacion;

import java.util.Set;
import java.util.UUID;

/**
 * Aviso directo con texto propio (p. ej. "su turno de adjudicación empezó"). La casilla siempre se incluye.
 * @param expedienteId puede ser nulo.
 */
public record NotificacionSolicitada(UUID destinatarioId, String asunto, String cuerpo, UUID expedienteId, Set<Canal> canales,
        String tipo) {
}
