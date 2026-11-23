package pe.gob.dreica.sice.tramite.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class EvaluadorCondicionesTest {

    private final Map<String, Object> atributos = Map.of(
            "tipoPlaza", List.of("EIB", "FRONTERA"),
            "nivel", "SECUNDARIA",
            "discapacidad", true);

    @Test
    void sinCondicionSiempreAplica() {
        assertThat(EvaluadorCondiciones.evaluar(null, atributos)).isTrue();
        assertThat(EvaluadorCondiciones.evaluar(Map.of(), atributos)).isTrue();
    }

    @Test
    void contieneSobreListas() {
        assertThat(EvaluadorCondiciones.evaluar(Map.of("atributo", "tipoPlaza", "contiene", "EIB"), atributos)).isTrue();
        assertThat(EvaluadorCondiciones.evaluar(Map.of("atributo", "tipoPlaza", "contiene", "RELIGIOSA"), atributos)).isFalse();
    }

    @Test
    void igualConTextoYBooleanos() {
        assertThat(EvaluadorCondiciones.evaluar(Map.of("atributo", "nivel", "igual", "SECUNDARIA"), atributos)).isTrue();
        assertThat(EvaluadorCondiciones.evaluar(Map.of("atributo", "discapacidad", "igual", true), atributos)).isTrue();
        assertThat(EvaluadorCondiciones.evaluar(Map.of("atributo", "licenciado", "igual", true), atributos)).isFalse();
    }

    @Test
    void combinacionesLogicas() {
        var eib = Map.<String, Object>of("atributo", "tipoPlaza", "contiene", "EIB");
        var religiosa = Map.<String, Object>of("atributo", "tipoPlaza", "contiene", "RELIGIOSA");
        assertThat(EvaluadorCondiciones.evaluar(Map.of("todos", List.of(eib, religiosa)), atributos)).isFalse();
        assertThat(EvaluadorCondiciones.evaluar(Map.of("alguno", List.of(eib, religiosa)), atributos)).isTrue();
        assertThat(EvaluadorCondiciones.evaluar(Map.of("no", religiosa), atributos)).isTrue();
    }

    @Test
    void rechazaOperadoresDesconocidos() {
        assertThatThrownBy(() -> EvaluadorCondiciones.validar(Map.of("atributo", "x", "script", "rm -rf")))
                .isInstanceOf(EvaluadorCondiciones.CondicionInvalidaException.class)
                .hasMessageContaining("script");
    }
}
