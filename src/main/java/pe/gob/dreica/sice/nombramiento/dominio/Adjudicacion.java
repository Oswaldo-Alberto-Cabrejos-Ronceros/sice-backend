package pe.gob.dreica.sice.nombramiento.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pe.gob.dreica.sice.compartido.error.ConflictoException;

@Entity
@Table(name = "adjudicacion")
public class Adjudicacion {

    @Id
    private UUID id;
    private UUID convocatoriaId;
    private UUID plazaId;
    private UUID postulacionId;
    private Instant adjudicadaEn;
    private int tiempoTrasladoMin;
    @Enumerated(EnumType.STRING)
    private TurnoAdjudicacion.Modalidad modalidad;
    private UUID operadorId;
    /** Índice único parcial en BD (plaza_id WHERE vigente): última barrera contra la doble adjudicación. */
    private boolean vigente;
    private String actaNumero;
    private UUID actaVersionId;
    private String actaSha256;
    private Instant actaFirmadaEn;
    private boolean conformidadPresencial;

    protected Adjudicacion() {
    }

    public Adjudicacion(UUID convocatoriaId, UUID plazaId, UUID postulacionId, Instant ahora, int tiempoTrasladoMin,
            TurnoAdjudicacion.Modalidad modalidad, UUID operadorId) {
        this.id = UUID.randomUUID();
        this.convocatoriaId = convocatoriaId;
        this.plazaId = plazaId;
        this.postulacionId = postulacionId;
        this.adjudicadaEn = ahora;
        this.tiempoTrasladoMin = tiempoTrasladoMin;
        this.modalidad = modalidad;
        this.operadorId = operadorId;
        this.vigente = true;
    }

    public void registrarActa(String numero, UUID versionId, String sha256, Instant firmadaEn, boolean presencial) {
        if (actaFirmadaEn != null) {
            throw new ConflictoException("acta-firmada", "El acta de adjudicación ya fue firmada.");
        }
        this.actaNumero = numero;
        this.actaVersionId = versionId;
        this.actaSha256 = sha256;
        this.actaFirmadaEn = firmadaEn;
        this.conformidadPresencial = presencial;
    }

    public UUID getId() { return id; }
    public UUID getConvocatoriaId() { return convocatoriaId; }
    public UUID getPlazaId() { return plazaId; }
    public UUID getPostulacionId() { return postulacionId; }
    public Instant getAdjudicadaEn() { return adjudicadaEn; }
    public int getTiempoTrasladoMin() { return tiempoTrasladoMin; }
    public TurnoAdjudicacion.Modalidad getModalidad() { return modalidad; }
    public UUID getOperadorId() { return operadorId; }
    public boolean isVigente() { return vigente; }
    public String getActaNumero() { return actaNumero; }
    public UUID getActaVersionId() { return actaVersionId; }
    public String getActaSha256() { return actaSha256; }
    public Instant getActaFirmadaEn() { return actaFirmadaEn; }
    public boolean isConformidadPresencial() { return conformidadPresencial; }
}
