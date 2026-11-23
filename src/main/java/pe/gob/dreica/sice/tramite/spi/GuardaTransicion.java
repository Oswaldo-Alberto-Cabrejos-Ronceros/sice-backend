package pe.gob.dreica.sice.tramite.spi;

/**
 * Condición adicional (además del permiso y del checklist) para ejecutar una transición.
 * Debe ser rápida y sin efectos: también se evalúa para mostrar las acciones disponibles.
 */
public interface GuardaTransicion {

    String codigoTipoTramite();

    String codigoAccion();

    ResultadoGuarda evaluar(ContextoTransicion contexto);
}
