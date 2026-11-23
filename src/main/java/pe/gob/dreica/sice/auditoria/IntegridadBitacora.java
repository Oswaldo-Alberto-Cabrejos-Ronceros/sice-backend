package pe.gob.dreica.sice.auditoria;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Consultas sobre la integridad de la bitácora para indicadores y datos abiertos. */
public interface IntegridadBitacora {

    /** Recorre la cadena (sin registrar la verificación como evento). */
    Resumen resumen();

    /**
     * Último hash de cada día: publicarlo en datos abiertos "ancla" la cadena; cualquier alteración posterior
     * de un evento de ese día quedaría en evidencia al comparar con lo publicado.
     */
    List<Ancla> anclasDiarias(LocalDate desde);

    record Resumen(long totalEventos, long eventosVerificados, boolean integra, Long primerEslabonRoto, Instant verificadoEn) {
    }

    record Ancla(LocalDate fecha, long eventos, long ultimaSecuencia, String ultimoHash) {
    }
}
