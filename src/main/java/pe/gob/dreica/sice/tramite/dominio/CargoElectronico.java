package pe.gob.dreica.sice.tramite.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "cargo_electronico")
public class CargoElectronico {

    @Id
    private UUID id;
    private UUID expedienteId;
    private String numeroRegistro;
    private String motivo;
    private Instant emitidoEn;
    private UUID emitidoPor;
    private UUID versionDocumentoId;
    private String sha256;

    protected CargoElectronico() {
    }

    public CargoElectronico(UUID expedienteId, String numeroRegistro, String motivo, Instant emitidoEn,
            UUID emitidoPor, UUID versionDocumentoId, String sha256) {
        this.id = UUID.randomUUID();
        this.expedienteId = expedienteId;
        this.numeroRegistro = numeroRegistro;
        this.motivo = motivo;
        this.emitidoEn = emitidoEn;
        this.emitidoPor = emitidoPor;
        this.versionDocumentoId = versionDocumentoId;
        this.sha256 = sha256;
    }

    public UUID getId() {
        return id;
    }

    public UUID getExpedienteId() {
        return expedienteId;
    }

    public String getNumeroRegistro() {
        return numeroRegistro;
    }

    public String getMotivo() {
        return motivo;
    }

    public Instant getEmitidoEn() {
        return emitidoEn;
    }

    public UUID getEmitidoPor() {
        return emitidoPor;
    }

    public UUID getVersionDocumentoId() {
        return versionDocumentoId;
    }

    public String getSha256() {
        return sha256;
    }
}
