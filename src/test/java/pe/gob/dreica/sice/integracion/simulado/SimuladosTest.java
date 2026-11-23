package pe.gob.dreica.sice.integracion.simulado;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import pe.gob.dreica.sice.integracion.Coordenada;

class SimuladosTest {

    @Test
    void laPersonaSimuladaEsDeterministaYLasFijasCoincidenConLaSemilla() {
        assertThat(DatosSimulados.persona("40000011")).isEqualTo(DatosSimulados.persona("40000011"));
        assertThat(DatosSimulados.persona("40000001").nombres()).isEqualTo("ROSA");
        assertThat(DatosSimulados.persona("40000001").fechaEmision()).isEqualTo(DatosSimulados.FECHA_EMISION);
    }

    @Test
    void elTiempoDeTrasladoCreceConLaDistancia() {
        var traslado = new AdaptadoresServiciosSimulados.TrasladoSimulado();
        var ica = new Coordenada(-14.0678, -75.7286);
        assertThat(traslado.minutos(ica, ica, false)).isEqualTo(5);
        int cerca = traslado.minutos(ica, new Coordenada(-14.0453, -75.6986), false);
        int lejos = traslado.minutos(ica, new Coordenada(-14.3492, -75.6714), true);
        assertThat(cerca).isBetween(10, 25);
        assertThat(lejos).isGreaterThan(cerca);
    }

    @Test
    void elCodigoDeFirmaEsDeUnSoloUsoYSeBloqueaTrasTresIntentos() {
        var props = new PropiedadesSimulacion(Duration.ZERO, Set.of(), true);
        var reloj = Clock.fixed(Instant.parse("2026-10-18T15:00:00Z"), ZoneOffset.UTC);
        var firma = new AdaptadoresServiciosSimulados.FirmaElectronicaSimulada(new AdaptadoresServiciosSimulados.SmsSimulado(), props, reloj);
        UUID usuario = UUID.randomUUID();

        String codigo = firma.solicitarCodigo(usuario, "912345678", "ACTA").codigoVisible();
        assertThat(firma.validar(usuario, "OTRO", codigo)).isFalse();
        assertThat(firma.validar(usuario, "ACTA", codigo)).isTrue();
        assertThat(firma.validar(usuario, "ACTA", codigo)).isFalse();

        String nuevo = firma.solicitarCodigo(usuario, "912345678", "ACTA").codigoVisible();
        firma.validar(usuario, "ACTA", "000000x");
        firma.validar(usuario, "ACTA", "000000y");
        firma.validar(usuario, "ACTA", "000000z");
        assertThat(firma.validar(usuario, "ACTA", nuevo)).isFalse();
    }
}
