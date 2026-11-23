package pe.gob.dreica.sice.tramite.spi;

import java.util.UUID;

import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;

/**
 * Regla propia de un proceso sobre qué documentos se pueden cargar según el estado del expediente
 * (p. ej. durante una subsanación, solo los documentos observados).
 */
public interface GuardaCargaDocumento {

    String codigoTipoTramite();

    ResultadoGuarda evaluar(UUID expedienteId, String codigoEstado, String requisitoCodigo, UsuarioActual actor);
}
