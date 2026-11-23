package pe.gob.dreica.sice.nombramiento.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "turno_adjudicacion")
public class TurnoAdjudicacion {

    public enum Estado { PROGRAMADO, EN_CURSO, ADJUDICADO, INASISTENCIA, SIN_PLAZA }

    public enum Modalidad { EN_LINEA, ASISTIDA }

    @Id
    private UUID id;
    private UUID convocatoriaId;
    private UUID postulacionId;
    private int puesto;
    private Instant inicioEstimado;
    private Instant inicio;
    private Instant fin;
    @Enumerated(EnumType.STRING)
    private Estado estado;
    @Enumerated(EnumType.STRING)
    private Modalidad modalidad;
    private UUID operadorId;
    @Version
    private long version;

    protected TurnoAdjudicacion() {
    }

    public TurnoAdjudicacion(UUID convocatoriaId, UUID postulacionId, int puesto, Instant inicioEstimado) {
        this.id = UUID.randomUUID();
        this.convocatoriaId = convocatoriaId;
        this.postulacionId = postulacionId;
        this.puesto = puesto;
        this.inicioEstimado = inicioEstimado;
        this.estado = Estado.PROGRAMADO;
    }

    public void iniciar(Instant ahora, Duration duracion) {
        this.estado = Estado.EN_CURSO;
        this.inicio = ahora;
        this.fin = ahora.plus(duracion);
    }

    public boolean enCurso(Instant ahora) {
        return estado == Estado.EN_CURSO && fin.isAfter(ahora);
    }

    public boolean vencido(Instant ahora) {
        return estado == Estado.EN_CURSO && !fin.isAfter(ahora);
    }

    public void registrarModalidad(Modalidad modalidad, UUID operadorId) {
        this.modalidad = modalidad;
        this.operadorId = operadorId;
    }

    public void terminar(Estado resultado, Instant ahora) {
        this.estado = resultado;
        if (fin == null || fin.isAfter(ahora)) {
            this.fin = ahora;
        }
    }

    public UUID getId() { return id; }
    public UUID getConvocatoriaId() { return convocatoriaId; }
    public UUID getPostulacionId() { return postulacionId; }
    public int getPuesto() { return puesto; }
    public Instant getInicioEstimado() { return inicioEstimado; }
    public Instant getInicio() { return inicio; }
    public Instant getFin() { return fin; }
    public Estado getEstado() { return estado; }
    public Modalidad getModalidad() { return modalidad; }
    public UUID getOperadorId() { return operadorId; }
}
