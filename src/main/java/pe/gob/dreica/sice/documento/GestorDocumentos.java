package pe.gob.dreica.sice.documento;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface GestorDocumentos {

    /** Registra una nueva versión del documento que cumple el requisito indicado. Valida que sea un PDF real. */
    VersionRegistrada registrarVersion(UUID expedienteId, String requisitoCodigo, String nombreArchivo,
            byte[] contenido, UUID actorId);

    /** Registra un documento generado por el sistema (cargo, constancia, acta). */
    VersionRegistrada registrarGenerado(UUID expedienteId, String tipo, String nombreArchivo, byte[] contenido,
            UUID actorId);

    List<DocumentoResumen> listar(UUID expedienteId);

    ContenidoDocumento contenido(UUID expedienteId, UUID versionId);

    /** Códigos de requisito que ya tienen al menos una versión cargada. */
    Set<String> requisitosConDocumento(UUID expedienteId);

    /** Por cada requisito con versión vigente, otros expedientes que contienen exactamente el mismo archivo (hash). */
    Map<String, List<UUID>> duplicados(UUID expedienteId);

    record VersionRegistrada(UUID documentoId, UUID versionId, int numero, String sha256, long tamano,
            Instant cargadoEn, List<UUID> duplicadoEnExpedientes) {
    }

    record DocumentoResumen(UUID documentoId, String requisitoCodigo, boolean generado, List<VersionResumen> versiones) {
    }

    record VersionResumen(UUID versionId, int numero, String nombreArchivo, long tamano, String sha256,
            UUID cargadoPor, Instant cargadoEn) {
    }

    record ContenidoDocumento(String nombreArchivo, String sha256, byte[] bytes) {
    }
}
