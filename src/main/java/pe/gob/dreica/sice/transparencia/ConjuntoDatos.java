package pe.gob.dreica.sice.transparencia;

import java.util.List;
import java.util.Map;

/**
 * Punto de extensión: un conjunto de datos abiertos. Las filas solo deben contener datos publicables
 * (DNI enmascarado, sin nombres, contacto ni domicilio).
 */
public interface ConjuntoDatos {

    String id();

    String titulo();

    String descripcion();

    String tema();

    /** Frecuencia de actualización, p. ej. "En tiempo real" o "Diaria". */
    String frecuencia();

    List<Campo> campos();

    /** Cada fila es un mapa campo → valor, en el orden de {@link #campos()}. */
    List<Map<String, Object>> filas();

    record Campo(String nombre, String tipo, String descripcion) {
    }
}
