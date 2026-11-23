package pe.gob.dreica.sice.transparencia;

import java.time.LocalDate;
import java.util.Map;

/** Uso del portal público: consultas ciudadanas y descargas de datos abiertos (indicador de transparencia). */
public interface EstadisticasPublicas {

    /** Consultas por recurso (consulta-expediente, datos-abiertos, nombramiento) entre dos fechas inclusive. */
    Map<String, Long> consultas(LocalDate desde, LocalDate hasta);

    int conjuntosPublicados();
}
