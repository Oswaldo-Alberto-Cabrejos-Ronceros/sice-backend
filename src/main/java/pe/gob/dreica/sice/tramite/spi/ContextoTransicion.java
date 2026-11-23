package pe.gob.dreica.sice.tramite.spi;

import java.util.Map;
import java.util.UUID;

import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;

/**
 * @param actor usuario que ejecuta; {@code null} cuando la ejecuta el sistema.
 * @param datosAuditoria mapa mutable: los efectos pueden agregar datos (hashes, decisiones) que quedarán en el
 *                       evento de la bitácora de esta transición.
 */
public record ContextoTransicion(UUID expedienteId, String codigoExpediente, String codigoTipoTramite,
        String codigoAccion, String estadoOrigen, String estadoDestino, UsuarioActual actor, String comentario,
        Map<String, Object> atributos, Map<String, Object> datosAuditoria) {
}
