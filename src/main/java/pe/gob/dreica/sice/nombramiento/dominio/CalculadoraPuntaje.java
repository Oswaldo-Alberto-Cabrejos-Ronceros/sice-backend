package pe.gob.dreica.sice.nombramiento.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Comparator;

/**
 * Puntaje final = (peso_examen × examen + peso_expediente × expediente) × (1 + bonificaciones/100).
 * Bonificaciones sobre el puntaje final: discapacidad (15 %) y licenciado de las FF. AA. (10 %), parametrizables.
 * Desempate: mayor puntaje de examen y luego la inscripción más antigua.
 */
public final class CalculadoraPuntaje {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private CalculadoraPuntaje() {
    }

    public static Puntaje calcular(BigDecimal examen, BigDecimal expediente, boolean discapacidad, boolean ffaa,
            BigDecimal pesoExamen, BigDecimal pesoExpediente, BigDecimal bonifDiscapacidad, BigDecimal bonifFfaa) {
        BigDecimal ex = examen == null ? BigDecimal.ZERO : examen;
        BigDecimal exp = expediente == null ? BigDecimal.ZERO : expediente;
        BigDecimal base = ex.multiply(pesoExamen).add(exp.multiply(pesoExpediente));
        BigDecimal bonif = BigDecimal.ZERO;
        if (discapacidad) {
            bonif = bonif.add(bonifDiscapacidad);
        }
        if (ffaa) {
            bonif = bonif.add(bonifFfaa);
        }
        BigDecimal total = base.multiply(BigDecimal.ONE.add(bonif.divide(CIEN, 6, RoundingMode.HALF_UP)));
        return new Puntaje(ex.setScale(3, RoundingMode.HALF_UP), exp.setScale(3, RoundingMode.HALF_UP),
                base.setScale(3, RoundingMode.HALF_UP), bonif.setScale(2, RoundingMode.HALF_UP),
                total.setScale(3, RoundingMode.HALF_UP));
    }

    public record Puntaje(BigDecimal examen, BigDecimal expediente, BigDecimal base, BigDecimal bonificacionPct,
            BigDecimal total) {
    }

    public record Candidato(Object referencia, Puntaje puntaje, Instant inscritoEn) {
    }

    public static final Comparator<Candidato> ORDEN_MERITO = Comparator
            .comparing((Candidato c) -> c.puntaje().total()).reversed()
            .thenComparing((Candidato c) -> c.puntaje().examen(), Comparator.reverseOrder())
            .thenComparing(Candidato::inscritoEn);
}
