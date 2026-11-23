package pe.gob.dreica.sice.indicadores;

import java.time.Instant;
import java.util.List;

/** Punto de extensión: indicadores propios de un proceso (p. ej. alertas confirmadas en el nombramiento). */
public interface ProveedorIndicadores {

    String codigoTipoTramite();

    List<Indicador> indicadores(Instant desde, Instant hasta);

    /** @param valor nulo cuando no hay datos suficientes. */
    record Indicador(String clave, String nombre, Double valor, String unidad, String descripcion) {
    }
}
