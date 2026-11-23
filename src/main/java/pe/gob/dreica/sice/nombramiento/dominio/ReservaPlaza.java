package pe.gob.dreica.sice.nombramiento.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "reserva_plaza")
public class ReservaPlaza {

    public enum Estado { ACTIVA, CONFIRMADA, LIBERADA, EXPIRADA }

    @Id
    private UUID id;
    private UUID plazaId;
    private UUID postulacionId;
    private UUID turnoId;
    private Instant reservadaEn;
    private Instant expiraEn;
    @Enumerated(EnumType.STRING)
    private Estado estado;
    @Enumerated(EnumType.STRING)
    private TurnoAdjudicacion.Modalidad modalidad;
    private UUID actorId;

    protected ReservaPlaza() {
    }

    public ReservaPlaza(UUID plazaId, UUID postulacionId, UUID turnoId, Instant ahora, Instant expiraEn,
            TurnoAdjudicacion.Modalidad modalidad, UUID actorId) {
        this.id = UUID.randomUUID();
        this.plazaId = plazaId;
        this.postulacionId = postulacionId;
        this.turnoId = turnoId;
        this.reservadaEn = ahora;
        this.expiraEn = expiraEn;
        this.estado = Estado.ACTIVA;
        this.modalidad = modalidad;
        this.actorId = actorId;
    }

    public boolean vigente(Instant ahora) {
        return estado == Estado.ACTIVA && expiraEn.isAfter(ahora);
    }

    public void cerrar(Estado nuevo) {
        this.estado = nuevo;
    }

    public UUID getId() { return id; }
    public UUID getPlazaId() { return plazaId; }
    public UUID getPostulacionId() { return postulacionId; }
    public UUID getTurnoId() { return turnoId; }
    public Instant getReservadaEn() { return reservadaEn; }
    public Instant getExpiraEn() { return expiraEn; }
    public Estado getEstado() { return estado; }
    public TurnoAdjudicacion.Modalidad getModalidad() { return modalidad; }
    public UUID getActorId() { return actorId; }
}
