package pe.gob.dreica.sice.tramite.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Intérprete de condiciones declarativas del checklist. Solo admite operadores cerrados, así que la
 * configuración en BD nunca ejecuta código arbitrario.
 * <pre>
 * {"atributo": "tipoPlaza", "contiene": "EIB"}
 * {"atributo": "nivel", "igual": "SECUNDARIA"}
 * {"atributo": "discapacidad", "igual": true}
 * {"todos": [cond, cond]}   {"alguno": [cond, cond]}   {"no": cond}
 * </pre>
 */
public final class EvaluadorCondiciones {

    private static final Set<String> CLAVES_VALIDAS = Set.of("atributo", "igual", "contiene", "todos", "alguno", "no");

    private EvaluadorCondiciones() {
    }

    public static boolean evaluar(Map<String, Object> condicion, Map<String, Object> atributos) {
        if (condicion == null || condicion.isEmpty()) {
            return true;
        }
        validarClaves(condicion);
        if (condicion.containsKey("todos")) {
            return subcondiciones(condicion.get("todos")).stream().allMatch(c -> evaluar(c, atributos));
        }
        if (condicion.containsKey("alguno")) {
            return subcondiciones(condicion.get("alguno")).stream().anyMatch(c -> evaluar(c, atributos));
        }
        if (condicion.containsKey("no")) {
            return !evaluar(comoMapa(condicion.get("no")), atributos);
        }
        Object nombre = condicion.get("atributo");
        if (!(nombre instanceof String atributo)) {
            throw new CondicionInvalidaException("Falta 'atributo' en la condición");
        }
        Object valor = atributos.get(atributo);
        if (condicion.containsKey("igual")) {
            return iguales(valor, condicion.get("igual"));
        }
        if (condicion.containsKey("contiene")) {
            Object buscado = condicion.get("contiene");
            if (valor instanceof Collection<?> coleccion) {
                return coleccion.stream().anyMatch(e -> iguales(e, buscado));
            }
            return valor instanceof String texto && buscado != null && texto.contains(buscado.toString());
        }
        throw new CondicionInvalidaException("La condición debe usar 'igual' o 'contiene'");
    }

    /** Lanza {@link CondicionInvalidaException} si la condición está mal formada (útil al configurar). */
    public static void validar(Map<String, Object> condicion) {
        evaluar(condicion, Map.of());
    }

    private static boolean iguales(Object a, Object b) {
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue()) == 0;
        }
        return Objects.equals(a == null ? null : a.toString(), b == null ? null : b.toString());
    }

    private static void validarClaves(Map<String, Object> condicion) {
        for (String clave : condicion.keySet()) {
            if (!CLAVES_VALIDAS.contains(clave)) {
                throw new CondicionInvalidaException("Operador no permitido: " + clave);
            }
        }
    }

    private static List<Map<String, Object>> subcondiciones(Object valor) {
        if (!(valor instanceof List<?> lista) || lista.isEmpty()) {
            throw new CondicionInvalidaException("'todos' y 'alguno' requieren una lista no vacía");
        }
        return lista.stream().map(EvaluadorCondiciones::comoMapa).toList();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> comoMapa(Object valor) {
        if (valor instanceof Map<?, ?> mapa) {
            return (Map<String, Object>) mapa;
        }
        throw new CondicionInvalidaException("Se esperaba un objeto de condición");
    }

    public static class CondicionInvalidaException extends RuntimeException {
        public CondicionInvalidaException(String mensaje) {
            super(mensaje);
        }
    }
}
