package pe.gob.dreica.sice.organizacion.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Set;

import org.junit.jupiter.api.Test;
import pe.gob.dreica.sice.organizacion.UnidadPlazo;

class CalendarioTest {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private final Calendario calendario = new Calendario(
            Set.of(LocalDate.of(2026, 10, 8), LocalDate.of(2026, 12, 25))::contains, LIMA);

    private static Instant lima(int anio, int mes, int dia, int hora) {
        return LocalDateTime.of(anio, mes, dia, hora, 0).atZone(LIMA).toInstant();
    }

    private static Instant finDelDia(int anio, int mes, int dia) {
        return LocalDateTime.of(anio, mes, dia, 23, 59, 59).atZone(LIMA).toInstant();
    }

    @Test
    void unDiaHabilDesdeViernesVenceElLunes() {
        assertThat(calendario.vencimiento(lima(2026, 10, 16, 10), 1, UnidadPlazo.HABILES))
                .isEqualTo(finDelDia(2026, 10, 19));
    }

    @Test
    void saltaLosFeriados() {
        // Miércoles 7 → el jueves 8 es feriado (Combate de Angamos) → vence el viernes 9.
        assertThat(calendario.vencimiento(lima(2026, 10, 7, 9), 1, UnidadPlazo.HABILES))
                .isEqualTo(finDelDia(2026, 10, 9));
    }

    @Test
    void cincoDiasHabilesCruzandoFinDeSemana() {
        assertThat(calendario.vencimiento(lima(2026, 10, 14, 15), 5, UnidadPlazo.HABILES))
                .isEqualTo(finDelDia(2026, 10, 21));
    }

    @Test
    void diasCalendarioYHoras() {
        assertThat(calendario.vencimiento(lima(2026, 12, 24, 8), 1, UnidadPlazo.CALENDARIO))
                .isEqualTo(finDelDia(2026, 12, 25));
        assertThat(calendario.vencimiento(lima(2026, 10, 16, 10), 4, UnidadPlazo.HORAS))
                .isEqualTo(lima(2026, 10, 16, 14));
    }

    @Test
    void finesDeSemanaYFeriadosNoSonHabiles() {
        assertThat(calendario.esHabil(LocalDate.of(2026, 10, 17))).isFalse();
        assertThat(calendario.esHabil(LocalDate.of(2026, 10, 8))).isFalse();
        assertThat(calendario.esHabil(LocalDate.of(2026, 10, 9))).isTrue();
    }
}
