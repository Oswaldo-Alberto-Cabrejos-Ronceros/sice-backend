package pe.gob.dreica.sice.identidad;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import pe.gob.dreica.sice.compartido.evento.EventoAuditable;

/** Eventos del módulo de identidad. Todos quedan en la bitácora. */
public final class EventosIdentidad {

    private EventosIdentidad() {
    }

    public record InicioSesionExitoso(UUID usuarioId, String ip) implements EventoAuditable {
        public String accion() { return "INICIO_SESION"; }
        public String tipoRecurso() { return "USUARIO"; }
        public String recursoId() { return usuarioId.toString(); }
        public UUID actorId() { return usuarioId; }
        public Map<String, Object> datos() { return Map.of("ip", String.valueOf(ip)); }
    }

    /** El DNI se guarda enmascarado: basta para investigar ataques sin exponer el dato. */
    public record InicioSesionFallido(String dniEnmascarado, String motivo, String ip) implements EventoAuditable {
        public String accion() { return "INICIO_SESION_FALLIDO"; }
        public String tipoRecurso() { return "USUARIO"; }
        public String recursoId() { return dniEnmascarado; }
        public UUID actorId() { return null; }
        public Map<String, Object> datos() { return Map.of("motivo", motivo, "ip", String.valueOf(ip)); }
    }

    public record SesionCerrada(UUID usuarioId) implements EventoAuditable {
        public String accion() { return "CIERRE_SESION"; }
        public String tipoRecurso() { return "USUARIO"; }
        public String recursoId() { return usuarioId.toString(); }
        public UUID actorId() { return usuarioId; }
    }

    public record UsuarioCreado(UUID usuarioId, List<String> roles, UUID actorId) implements EventoAuditable {
        public String accion() { return "USUARIO_CREADO"; }
        public String tipoRecurso() { return "USUARIO"; }
        public String recursoId() { return usuarioId.toString(); }
        public Map<String, Object> datos() { return Map.of("roles", roles); }
    }

    public record UsuarioModificado(UUID usuarioId, String cambio, Map<String, Object> detalle, UUID actorId)
            implements EventoAuditable {
        public String accion() { return "USUARIO_MODIFICADO"; }
        public String tipoRecurso() { return "USUARIO"; }
        public String recursoId() { return usuarioId.toString(); }
        public Map<String, Object> datos() { return Map.of("cambio", cambio, "detalle", detalle); }
    }

    public record RolModificado(String codigoRol, String cambio, List<String> permisos, UUID actorId)
            implements EventoAuditable {
        public String accion() { return "ROL_" + cambio; }
        public String tipoRecurso() { return "ROL"; }
        public String recursoId() { return codigoRol; }
        public Map<String, Object> datos() { return Map.of("permisos", permisos); }
    }

    public record ConsentimientoRegistrado(UUID consentimientoId, UUID usuarioId, String finalidad,
            String versionTexto, boolean otorgado) implements EventoAuditable {
        public String accion() { return otorgado ? "CONSENTIMIENTO_OTORGADO" : "CONSENTIMIENTO_REVOCADO"; }
        public String tipoRecurso() { return "CONSENTIMIENTO"; }
        public String recursoId() { return consentimientoId.toString(); }
        public UUID actorId() { return usuarioId; }
        public Map<String, Object> datos() { return Map.of("finalidad", finalidad, "version", versionTexto); }
    }
}
