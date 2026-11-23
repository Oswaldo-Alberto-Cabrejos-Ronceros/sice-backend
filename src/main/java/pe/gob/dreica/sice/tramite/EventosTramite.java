package pe.gob.dreica.sice.tramite;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import pe.gob.dreica.sice.compartido.evento.EventoAuditable;

public final class EventosTramite {

    private EventosTramite() {
    }

    public record ExpedienteCreado(UUID expedienteId, String codigo, String tipoTramite, String estadoInicial,
            UUID solicitanteId, UUID actorId) implements EventoAuditable {
        public String accion() { return "EXPEDIENTE_CREADO"; }
        public String tipoRecurso() { return "EXPEDIENTE"; }
        public String recursoId() { return codigo; }
        public Map<String, Object> datos() {
            return Map.of("tipoTramite", tipoTramite, "estado", estadoInicial, "solicitante", solicitanteId.toString());
        }
    }

    /** {@code hito} no es nulo cuando la transición marca un hito medible (E1..E6). */
    public record TransicionEjecutada(UUID expedienteId, String codigo, String tipoTramite, String accion,
            String estadoOrigen, String estadoDestino, String hito, long segundosEnEstadoAnterior, UUID actorId,
            Map<String, Object> adicionales, String comentario) implements EventoAuditable {
        public String accion() { return "TRANSICION_" + accion; }
        public String tipoRecurso() { return "EXPEDIENTE"; }
        public String recursoId() { return codigo; }
        public Map<String, Object> datos() {
            var datos = new HashMap<String, Object>(adicionales == null ? Map.of() : adicionales);
            datos.put("origen", estadoOrigen);
            datos.put("destino", estadoDestino);
            datos.put("segundosEnEstadoAnterior", segundosEnEstadoAnterior);
            return datos;
        }
    }

    public record ExpedienteDerivado(UUID expedienteId, String codigo, UUID derivacionId, UUID deUnidadId,
            UUID aUnidadId, UUID aUsuarioId, String motivo, UUID actorId) implements EventoAuditable {
        public String accion() { return "EXPEDIENTE_DERIVADO"; }
        public String tipoRecurso() { return "EXPEDIENTE"; }
        public String recursoId() { return codigo; }
        public Map<String, Object> datos() {
            var datos = new HashMap<String, Object>();
            datos.put("derivacion", derivacionId.toString());
            datos.put("deUnidad", String.valueOf(deUnidadId));
            datos.put("aUnidad", aUnidadId.toString());
            datos.put("aUsuario", aUsuarioId == null ? "" : aUsuarioId.toString());
            datos.put("motivo", motivo);
            return datos;
        }
    }

    public record DerivacionRecibida(UUID expedienteId, String codigo, UUID derivacionId, UUID actorId)
            implements EventoAuditable {
        public String accion() { return "DERIVACION_RECIBIDA"; }
        public String tipoRecurso() { return "EXPEDIENTE"; }
        public String recursoId() { return codigo; }
        public Map<String, Object> datos() { return Map.of("derivacion", derivacionId.toString()); }
    }

    public record CargoEmitido(UUID expedienteId, String codigo, String numeroRegistro, String sha256, UUID actorId)
            implements EventoAuditable {
        public String accion() { return "CARGO_EMITIDO"; }
        public String tipoRecurso() { return "CARGO"; }
        public String recursoId() { return numeroRegistro; }
        public Map<String, Object> datos() { return Map.of("expediente", codigo, "sha256", sha256); }
    }

    public record TipoTramiteRegistrado(UUID tipoTramiteId, String codigo, int version, UUID actorId)
            implements EventoAuditable {
        public String accion() { return "TIPO_TRAMITE_REGISTRADO"; }
        public String tipoRecurso() { return "TIPO_TRAMITE"; }
        public String recursoId() { return codigo + "@v" + version; }
    }
}
