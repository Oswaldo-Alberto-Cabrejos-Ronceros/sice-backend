package pe.gob.dreica.sice.organizacion.dominio;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.function.Predicate;

import pe.gob.dreica.sice.organizacion.UnidadPlazo;

/** Reglas puras del cómputo de plazos; no accede a la base de datos para poder probarse aislada. */
public final class Calendario {

    private static final LocalTime FIN_DEL_DIA = LocalTime.of(23, 59, 59);

    private final Predicate<LocalDate> esFeriado;
    private final ZoneId zona;

    public Calendario(Predicate<LocalDate> esFeriado, ZoneId zona) {
        this.esFeriado = esFeriado;
        this.zona = zona;
    }

    public boolean esHabil(LocalDate fecha) {
        var dia = fecha.getDayOfWeek();
        return dia != DayOfWeek.SATURDAY && dia != DayOfWeek.SUNDAY && !esFeriado.test(fecha);
    }

    public Instant vencimiento(Instant desde, int cantidad, UnidadPlazo unidad) {
        if (cantidad < 0) {
            throw new IllegalArgumentException("El plazo no puede ser negativo");
        }
        LocalDate inicio = desde.atZone(zona).toLocalDate();
        return switch (unidad) {
            case HORAS -> desde.plus(cantidad, ChronoUnit.HOURS);
            case CALENDARIO -> finDelDia(inicio.plusDays(cantidad));
            case HABILES -> {
                LocalDate dia = inicio;
                int contados = 0;
                while (contados < cantidad) {
                    dia = dia.plusDays(1);
                    if (esHabil(dia)) {
                        contados++;
                    }
                }
                yield finDelDia(dia);
            }
        };
    }

    public int diasHabilesEntre(Instant desde, Instant hasta) {
        LocalDate inicio = desde.atZone(zona).toLocalDate();
        LocalDate fin = hasta.atZone(zona).toLocalDate();
        int dias = 0;
        for (LocalDate d = inicio.plusDays(1); !d.isAfter(fin); d = d.plusDays(1)) {
            if (esHabil(d)) {
                dias++;
            }
        }
        return dias;
    }

    private Instant finDelDia(LocalDate dia) {
        return dia.atTime(FIN_DEL_DIA).atZone(zona).toInstant();
    }
}
