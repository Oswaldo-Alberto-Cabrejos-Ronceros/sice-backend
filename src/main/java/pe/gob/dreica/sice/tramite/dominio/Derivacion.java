package pe.gob.dreica.sice.tramite.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "derivacion")
public class Derivacion {

    @Id
    private UUID id;
    private UUID expedienteId;
    private UUID deUnidadId;
    private UUID aUnidadId;
    private UUID deUsuarioId;
    private UUID aUsuarioId;
    private String motivo;
    private Instant derivadoEn;
    private Instant recibidoEn;
    private UUID recibidoPor;

    protected Derivacion() {
    }

    public Derivacion(UUID expedienteId, UUID deUnidadId, UUID aUnidadId, UUID deUsuarioId, UUID aUsuarioId,
            String motivo, Instant derivadoEn) {
        this.id = UUID.randomUUID();
        this.expedienteId = expedienteId;
        this.deUnidadId = deUnidadId;
        this.aUnidadId = aUnidadId;
        this.deUsuarioId = deUsuarioId;
        this.aUsuarioId = aUsuarioId;
        this.motivo = motivo;
        this.derivadoEn = derivadoEn;
    }

    public void recibir(UUID usuarioId, Instant ahora) {
        if (recibidoEn != null) {
            throw new IllegalStateException("La derivación ya fue recibida");
        }
        this.recibidoPor = usuarioId;
        this.recibidoEn = ahora;
    }

    public boolean pendiente() {
        return recibidoEn == null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getExpedienteId() {
        return expedienteId;
    }

    public UUID getDeUnidadId() {
        return deUnidadId;
    }

    public UUID getAUnidadId() {
        return aUnidadId;
    }

    public UUID getDeUsuarioId() {
        return deUsuarioId;
    }

    public UUID getAUsuarioId() {
        return aUsuarioId;
    }

    public String getMotivo() {
        return motivo;
    }

    public Instant getDerivadoEn() {
        return derivadoEn;
    }

    public Instant getRecibidoEn() {
        return recibidoEn;
    }

    public UUID getRecibidoPor() {
        return recibidoPor;
    }
}
