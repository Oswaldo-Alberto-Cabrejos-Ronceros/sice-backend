package pe.gob.dreica.sice.tramite.spi;

import java.util.Set;

/** Declara un proceso de negocio construido sobre el motor. */
public interface DefinicionProceso {

    /** Código del tipo de trámite configurado en BD (p. ej. {@code NOMBRAMIENTO_DOCENTE}). */
    String codigoTipoTramite();

    /** Hitos que el tablero de KPI mide para este proceso (p. ej. E1..E6). */
    Set<String> hitosMedibles();
}
