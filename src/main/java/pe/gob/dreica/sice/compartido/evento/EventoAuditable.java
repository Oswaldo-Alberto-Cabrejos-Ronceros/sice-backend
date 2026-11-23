package pe.gob.dreica.sice.compartido.evento;

import java.util.Map;
import java.util.UUID;

/**
 * Contrato de todo evento de dominio que debe quedar en la bitácora de auditoría.
 * El módulo de auditoría escucha esta interfaz; así no depende de los módulos que publican.
 */
public interface EventoAuditable {

    /** Verbo en mayúsculas, p. ej. {@code EXPEDIENTE_CREADO}. */
    String accion();

    String tipoRecurso();

    String recursoId();

    /** Usuario que originó el evento; {@code null} si fue el sistema o un anónimo. */
    UUID actorId();

    /** Expediente relacionado o {@code null}. */
    default UUID expedienteId() {
        return null;
    }

    /** Hito medible (E1..E6) o {@code null}. */
    default String hito() {
        return null;
    }

    /** Datos adicionales. No incluir contraseñas ni datos personales innecesarios. */
    default Map<String, Object> datos() {
        return Map.of();
    }
}
