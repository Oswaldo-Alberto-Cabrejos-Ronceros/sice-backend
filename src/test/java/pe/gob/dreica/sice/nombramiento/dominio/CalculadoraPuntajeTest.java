package pe.gob.dreica.sice.nombramiento.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class CalculadoraPuntajeTest {

    private static final BigDecimal P_EXAMEN = new BigDecimal("0.70");
    private static final BigDecimal P_EXPEDIENTE = new BigDecimal("0.30");
    private static final BigDecimal B_DISC = new BigDecimal("15");
    private static final BigDecimal B_FFAA = new BigDecimal("10");

    private static CalculadoraPuntaje.Puntaje calcular(String examen, String expediente, boolean disc, boolean ffaa) {
        return CalculadoraPuntaje.calcular(new BigDecimal(examen), new BigDecimal(expediente), disc, ffaa,
                P_EXAMEN, P_EXPEDIENTE, B_DISC, B_FFAA);
    }

    @Test
    void ponderaExamenYExpediente() {
        var p = calcular("80", "60", false, false);
        assertThat(p.base()).isEqualByComparingTo("74.000");
        assertThat(p.total()).isEqualByComparingTo("74.000");
    }

    @Test
    void lasBonificacionesSeSumanSobreElPuntajeFinal() {
        assertThat(calcular("80", "60", true, false).total()).isEqualByComparingTo("85.100");
        var ambas = calcular("80", "60", true, true);
        assertThat(ambas.bonificacionPct()).isEqualByComparingTo("25");
        assertThat(ambas.total()).isEqualByComparingTo("92.500");
    }

    @Test
    void desempataPorExamenYLuegoPorAntiguedadDeInscripcion() {
        Instant t = Instant.parse("2026-10-01T10:00:00Z");
        var a = new CalculadoraPuntaje.Candidato("A", calcular("70", "80", false, false), t.plusSeconds(60)); // 73
        var b = new CalculadoraPuntaje.Candidato("B", calcular("76", "66", false, false), t.plusSeconds(30)); // 73, mejor examen
        var c = new CalculadoraPuntaje.Candidato("C", calcular("70", "80", false, false), t);                 // 73, inscrito antes que A
        var d = new CalculadoraPuntaje.Candidato("D", calcular("90", "90", false, false), t.plusSeconds(90));
        var lista = new ArrayList<>(List.of(a, b, c, d));
        lista.sort(CalculadoraPuntaje.ORDEN_MERITO);
        assertThat(lista).extracting(CalculadoraPuntaje.Candidato::referencia).containsExactly("D", "B", "C", "A");
    }
}
