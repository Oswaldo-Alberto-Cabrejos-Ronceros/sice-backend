package pe.gob.dreica.sice.compartido.json;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class JsonCanonicoTest {

    @Test
    void ordenaLasClavesSinImportarElOrdenDeInsercion() {
        var a = new LinkedHashMap<String, Object>();
        a.put("z", 1);
        a.put("a", Map.of("y", 2, "b", 3));
        var b = new LinkedHashMap<String, Object>();
        b.put("a", Map.of("b", 3, "y", 2));
        b.put("z", 1);
        assertThat(JsonCanonico.escribir(a)).isEqualTo(JsonCanonico.escribir(b)).isEqualTo("{\"a\":{\"b\":3,\"y\":2},\"z\":1}");
    }

    @Test
    void leeYEscribeIdaYVuelta() {
        assertThat(JsonCanonico.leerMapa("{\"x\":true}")).containsEntry("x", true);
        assertThat(JsonCanonico.leerMapa(null)).isEmpty();
        assertThat(JsonCanonico.escribir(null)).isEqualTo("{}");
    }
}
