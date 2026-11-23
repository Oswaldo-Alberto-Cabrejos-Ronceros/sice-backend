package pe.gob.dreica.sice.nombramiento.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pe.gob.dreica.sice.compartido.error.ConflictoException;

/**
 * Alerta del motor de reglas. Nunca cambia el estado del expediente: solo prioriza la revisión humana
 * (human-in-the-loop). El Comité la confirma o la descarta con un motivo.
 */
@Entity
@Table(name = "alerta")
public class Alerta {

    public enum Tipo { DOCUMENTO_DUPLICADO, INCONSISTENCIA, TITULO_NO_REGISTRADO, ANTECEDENTES, POSTULACION_SOSPECHOSA, CONFLICTO_INTERES, VIGENCIA }

    public enum Severidad { ALTA, MEDIA, BAJA }

    public enum Estado { PENDIENTE, CONFIRMADA, DESCARTADA }

    @Id
    private UUID id;
    private UUID postulacionId;
    @Enumerated(EnumType.STRING)
    private Tipo tipo;
    @Enumerated(EnumType.STRING)
    private Severidad severidad;
    private String requisitoCodigo;
    private String detalle;
    @Enumerated(EnumType.STRING)
    private Estado estado;
    private Instant creadaEn;
    private UUID decididoPor;
    private Instant decididoEn;
    private String motivoDecision;

    protected Alerta() {
    }

    public Alerta(UUID postulacionId, Tipo tipo, Severidad severidad, String requisitoCodigo, String detalle,
            Instant ahora) {
        this.id = UUID.randomUUID();
        this.postulacionId = postulacionId;
        this.tipo = tipo;
        this.severidad = severidad;
        this.requisitoCodigo = requisitoCodigo;
        this.detalle = detalle;
        this.estado = Estado.PENDIENTE;
        this.creadaEn = ahora;
    }

    public void decidir(boolean confirmar, String motivo, UUID actor, Instant ahora) {
        if (estado != Estado.PENDIENTE) {
            throw new ConflictoException("alerta-decidida", "La alerta ya fue revisada.");
        }
        this.estado = confirmar ? Estado.CONFIRMADA : Estado.DESCARTADA;
        this.motivoDecision = motivo;
        this.decididoPor = actor;
        this.decididoEn = ahora;
    }

    public UUID getId() { return id; }
    public UUID getPostulacionId() { return postulacionId; }
    public Tipo getTipo() { return tipo; }
    public Severidad getSeveridad() { return severidad; }
    public String getRequisitoCodigo() { return requisitoCodigo; }
    public String getDetalle() { return detalle; }
    public Estado getEstado() { return estado; }
    public Instant getCreadaEn() { return creadaEn; }
    public UUID getDecididoPor() { return decididoPor; }
    public Instant getDecididoEn() { return decididoEn; }
    public String getMotivoDecision() { return motivoDecision; }
}
