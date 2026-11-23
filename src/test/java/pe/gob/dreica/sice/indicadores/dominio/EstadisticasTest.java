package pe.gob.dreica.sice.indicadores.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class EstadisticasTest {

    @Test
    void mediaMedianaYPercentil90() {
        var datos = List.of(1.0, 2.0, 3.0, 4.0, 10.0);
        assertThat(Estadisticas.media(datos)).isEqualTo(4.0);
        assertThat(Estadisticas.mediana(datos)).isEqualTo(3.0);
        assertThat(Estadisticas.percentil(datos, 90)).isEqualTo(10.0);
    }

    @Test
    void sinDatosDevuelveNulo() {
        assertThat(Estadisticas.media(List.of())).isNull();
        assertThat(Estadisticas.porcentaje(1, 0)).isNull();
    }

    @Test
    void variacionPorcentualEntreLineaBaseYSistema() {
        assertThat(Estadisticas.variacion(40.0, 10.0)).isEqualTo(-75.0);
        assertThat(Estadisticas.porcentaje(1, 3)).isEqualTo(33.33);
    }
}
