package pe.gob.dreica.sice.compartido.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import pe.gob.dreica.sice.compartido.web.LimitadorTasaFiltro.PropiedadesLimiteTasa;
import pe.gob.dreica.sice.compartido.web.LimitadorTasaFiltro.Regla;

class LimitadorTasaFiltroTest {

    private final Clock reloj = Clock.fixed(Instant.parse("2026-10-20T15:00:10Z"), ZoneOffset.UTC);
    private final LimitadorTasaFiltro filtro = new LimitadorTasaFiltro(new PropiedadesLimiteTasa(true, List.of(
            new Regla("/api/auth/login", 3),
            new Regla("/api/publico/expedientes/**", 5),
            new Regla("/api/publico/**", 50))), reloj);

    @Test
    void cuentaPorReglaYNoPorUrlParaFrenarLaEnumeracion() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(llamar("/api/publico/expedientes/DREI-2026-TG-00000" + i, "10.0.0.1")).isEqualTo(200);
        }
        assertThat(llamar("/api/publico/expedientes/DREI-2026-TG-000099", "10.0.0.1")).isEqualTo(429);
        // Otra IP y otra regla tienen su propio contador.
        assertThat(llamar("/api/publico/expedientes/DREI-2026-TG-000099", "10.0.0.2")).isEqualTo(200);
        assertThat(llamar("/api/publico/datos-abiertos", "10.0.0.1")).isEqualTo(200);
    }

    @Test
    void elLoginTieneSuPropioLimiteYLasRutasPrivadasNoSeLimitan() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertThat(llamar("/api/auth/login", "10.0.0.3")).isEqualTo(200);
        }
        var respuesta = new MockHttpServletResponse();
        filtro.doFilter(peticion("/api/auth/login", "10.0.0.3"), respuesta, new MockFilterChain());
        assertThat(respuesta.getStatus()).isEqualTo(429);
        assertThat(respuesta.getHeader("Retry-After")).isEqualTo("50");
        assertThat(respuesta.getContentAsString()).contains("limite-solicitudes");
        for (int i = 0; i < 100; i++) {
            assertThat(llamar("/api/expedientes", "10.0.0.3")).isEqualTo(200);
        }
    }

    private int llamar(String uri, String ip) throws Exception {
        var respuesta = new MockHttpServletResponse();
        filtro.doFilter(peticion(uri, ip), respuesta, new MockFilterChain());
        return respuesta.getStatus();
    }

    private static MockHttpServletRequest peticion(String uri, String ip) {
        var p = new MockHttpServletRequest("POST", uri);
        p.setRemoteAddr(ip);
        return p;
    }
}
