package pe.gob.dreica.sice.nombramiento.dominio;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "toma_posesion")
public class TomaPosesion {

    @Id
    private UUID id;
    private UUID resolucionId;
    private LocalDate fechaAsuncion;
    private UUID actaVersionId;
    private String sha256;
    private Instant firmadaEn;

    protected TomaPosesion() {
    }

    public TomaPosesion(UUID resolucionId, LocalDate fechaAsuncion, UUID actaVersionId, String sha256, Instant firmadaEn) {
        this.id = UUID.randomUUID();
        this.resolucionId = resolucionId;
        this.fechaAsuncion = fechaAsuncion;
        this.actaVersionId = actaVersionId;
        this.sha256 = sha256;
        this.firmadaEn = firmadaEn;
    }

    public UUID getId() { return id; }
    public UUID getResolucionId() { return resolucionId; }
    public LocalDate getFechaAsuncion() { return fechaAsuncion; }
    public UUID getActaVersionId() { return actaVersionId; }
    public String getSha256() { return sha256; }
    public Instant getFirmadaEn() { return firmadaEn; }
}
