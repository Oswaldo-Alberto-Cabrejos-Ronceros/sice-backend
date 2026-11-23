package pe.gob.dreica.sice.tramite.spi;

/**
 * Efecto que se ejecuta en la misma transacción, después de cambiar el estado
 * (generar un acta, invocar verificaciones, publicar resultados...). Si falla, la transición se revierte.
 */
public interface EfectoTransicion {

    String codigoTipoTramite();

    String codigoAccion();

    void aplicar(ContextoTransicion contexto);
}
