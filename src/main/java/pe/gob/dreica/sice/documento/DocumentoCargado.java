package pe.gob.dreica.sice.documento;

import java.util.Map;
import java.util.UUID;

import pe.gob.dreica.sice.compartido.evento.EventoAuditable;

/** Se publica por cada versión cargada o generada; la bitácora guarda su hash. */
public record DocumentoCargado(UUID versionId, UUID expedienteId, String requisitoCodigo, int numeroVersion,
        String sha256, long tamano, boolean generado, UUID actorId) implements EventoAuditable {

    @Override
    public String accion() {
        return generado ? "DOCUMENTO_GENERADO" : "DOCUMENTO_CARGADO";
    }

    @Override
    public String tipoRecurso() {
        return "DOCUMENTO";
    }

    @Override
    public String recursoId() {
        return versionId.toString();
    }

    @Override
    public Map<String, Object> datos() {
        return Map.of("requisito", requisitoCodigo, "version", numeroVersion, "sha256", sha256, "tamano", tamano);
    }
}
