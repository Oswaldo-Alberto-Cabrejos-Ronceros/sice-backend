package pe.gob.dreica.sice.organizacion.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Set;

import org.junit.jupiter.api.Test;

class DiasHabilesTest {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private final Calendario calendario = new Calendario(Set.of(LocalDate.of(2026, 10, 8))::contains, LIMA);

    @Test
    void cuentaSoloDiasHabilesSinElDiaDeInicio() {
        var lunes = LocalDateTime.of(2026, 10, 5, 9, 0).atZone(LIMA).toInstant();
        var lunesSiguiente = LocalDateTime.of(2026, 10, 12, 9, 0).atZone(LIMA).toInstant();
        // Martes a viernes (4) menos el feriado del 8 de octubre = 3, más el lunes 12 = 4.
        assertThat(calendario.diasHabilesEntre(lunes, lunesSiguiente)).isEqualTo(4);
        assertThat(calendario.diasHabilesEntre(lunes, lunes)).isZero();
    }
}
