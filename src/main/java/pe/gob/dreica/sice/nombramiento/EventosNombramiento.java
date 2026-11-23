package pe.gob.dreica.sice.nombramiento;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import pe.gob.dreica.sice.compartido.evento.EventoAuditable;

/** Eventos del proceso de nombramiento. Los auditables quedan en la bitácora con hash encadenado. */
public final class EventosNombramiento {

    private EventosNombramiento() {
    }

    /** Evento genérico auditable del proceso: evita una clase por cada acción administrativa. */
    public record AccionRegistrada(String accion, String tipoRecurso, String recursoId, UUID expedienteId,
            Map<String, Object> datos, UUID actorId) implements EventoAuditable {
    }

    /** Solicita verificar documentos con la PIDE (se procesa de forma asíncrona tras confirmar la transacción). */
    public record VerificacionSolicitada(UUID postulacionId, List<String> requisitos) {
    }

    /** Cambió algo en la sala de adjudicación: los clientes conectados por SSE deben refrescar. */
    public record CambioAdjudicacion(UUID convocatoriaId, String tipo) {
    }
}
