package pe.gob.dreica.sice.identidad.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class UsuarioTest {

    private final Instant ahora = Instant.parse("2026-10-18T15:00:00Z");

    @Test
    void seBloqueaAlQuintoFalloYSeDesbloqueaAlVencer() {
        var usuario = new Usuario("12345678", "Ana", "Pérez", null, null, "x", null, ahora);
        for (int i = 1; i <= 4; i++) {
            assertThat(usuario.registrarFallo(ahora, 5, Duration.ofMinutes(15))).isFalse();
        }
        assertThat(usuario.registrarFallo(ahora, 5, Duration.ofMinutes(15))).isTrue();
        assertThat(usuario.estaBloqueado(ahora.plusSeconds(60))).isTrue();
        assertThat(usuario.estaBloqueado(ahora.plus(Duration.ofMinutes(16)))).isFalse();
    }

    @Test
    void unAccesoCorrectoReiniciaElContador() {
        var usuario = new Usuario("12345678", "Ana", "Pérez", null, null, "x", null, ahora);
        usuario.registrarFallo(ahora, 5, Duration.ofMinutes(15));
        usuario.registrarExito();
        assertThat(usuario.getIntentosFallidos()).isZero();
    }
}
