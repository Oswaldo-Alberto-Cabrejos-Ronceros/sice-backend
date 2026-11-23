package pe.gob.dreica.sice.organizacion;

import java.time.Instant;
import java.time.LocalDate;

public interface CalendarioHabil {

    boolean esHabil(LocalDate fecha);

    /**
     * Instante en que vence un plazo que empieza en {@code desde}. Para días hábiles y calendario,
     * el plazo se cuenta desde el día siguiente y vence al final del último día (hora de Lima).
     */
    Instant vencimiento(Instant desde, int cantidad, UnidadPlazo unidad);

    /** Días hábiles transcurridos entre dos instantes (sin contar el día de inicio), en hora de Lima. */
    int diasHabilesEntre(Instant desde, Instant hasta);
}
