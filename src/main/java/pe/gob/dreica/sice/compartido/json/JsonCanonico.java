package pe.gob.dreica.sice.compartido.json;

import java.util.Map;

import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Serialización JSON determinista (claves ordenadas, sin espacios). La usa la bitácora:
 * el mismo contenido debe producir siempre el mismo texto para que el hash sea reproducible.
 */
public final class JsonCanonico {

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
            .build();

    private JsonCanonico() {
    }

    public static String escribir(Object valor) {
        return MAPPER.writeValueAsString(valor == null ? Map.of() : valor);
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> leerMapa(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        return MAPPER.readValue(json, Map.class);
    }
}
