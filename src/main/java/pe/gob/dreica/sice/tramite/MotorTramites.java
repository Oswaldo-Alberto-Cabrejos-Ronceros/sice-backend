package pe.gob.dreica.sice.tramite;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Operaciones del motor para los módulos de proceso (p. ej. nombramiento docente).
 * Las reglas de permisos se aplican con el usuario autenticado; las variantes "sistema" son para
 * acciones automáticas (jobs, respuestas de servicios externos) y quedan en la bitácora sin actor.
 */
public interface MotorTramites {

    ExpedienteResumen crear(String codigoTipoTramite, String asunto, UUID solicitanteId, Map<String, Object> atributos);

    ExpedienteResumen ejecutarTransicion(UUID expedienteId, String codigoAccion, String comentario);

    /** Igual que la anterior; {@code datosAuditoria} se agrega al evento de la bitácora (p. ej. motivo, hashes). */
    ExpedienteResumen ejecutarTransicion(UUID expedienteId, String codigoAccion, String comentario,
            Map<String, Object> datosAuditoria);

    ExpedienteResumen ejecutarTransicionSistema(UUID expedienteId, String codigoAccion, String comentario);

    ExpedienteResumen ejecutarTransicionSistema(UUID expedienteId, String codigoAccion, String comentario,
            Map<String, Object> datosAuditoria);

    /** Unidad orgánica y responsable actual (para procesos que derivan por regla de negocio). */
    void reasignar(UUID expedienteId, UUID unidadId);

    ExpedienteResumen obtener(UUID expedienteId);

    void actualizarAtributos(UUID expedienteId, Map<String, Object> atributos);

    /** Expedientes abiertos cuyo plazo vence pronto (según la alerta previa del estado) o ya venció. */
    java.util.List<PlazoPorVencer> plazosPorVencer(Instant ahora);

    record ExpedienteResumen(UUID id, String codigo, String tipoTramite, String estado, boolean cerrado,
            UUID solicitanteId, Instant abiertoEn, Instant venceEn, String estadoNombre, String tipoTramiteNombre,
            UUID responsableId) {
    }

    /** @param atiendeSolicitante el plazo corre para el ciudadano (si no, para el responsable interno). */
    record PlazoPorVencer(UUID expedienteId, String codigo, String tipoTramite, String estado, String estadoNombre,
            Instant venceEn, boolean vencido, boolean atiendeSolicitante, UUID solicitanteId, UUID responsableId) {
    }
}
