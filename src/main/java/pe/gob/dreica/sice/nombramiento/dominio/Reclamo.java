package pe.gob.dreica.sice.nombramiento.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pe.gob.dreica.sice.compartido.error.ConflictoException;

@Entity
@Table(name = "reclamo")
public class Reclamo {

    public enum Estado { PENDIENTE, FUNDADO, INFUNDADO }

    @Id
    private UUID id;
    private UUID postulacionId;
    private UUID cuadroId;
    private String fundamento;
    @Enumerated(EnumType.STRING)
    private Estado estado;
    private Instant presentadoEn;
    private String respuesta;
    private UUID resueltoPor;
    private Instant resueltoEn;
    private BigDecimal puntajeExpedienteCorregido;

    protected Reclamo() {
    }

    public Reclamo(UUID postulacionId, UUID cuadroId, String fundamento, Instant ahora) {
        this.id = UUID.randomUUID();
        this.postulacionId = postulacionId;
        this.cuadroId = cuadroId;
        this.fundamento = fundamento;
        this.estado = Estado.PENDIENTE;
        this.presentadoEn = ahora;
    }

    public void resolver(boolean fundado, String respuesta, BigDecimal puntajeCorregido, UUID actor, Instant ahora) {
        if (estado != Estado.PENDIENTE) {
            throw new ConflictoException("reclamo-resuelto", "El reclamo ya fue resuelto.");
        }
        this.estado = fundado ? Estado.FUNDADO : Estado.INFUNDADO;
        this.respuesta = respuesta;
        this.puntajeExpedienteCorregido = fundado ? puntajeCorregido : null;
        this.resueltoPor = actor;
        this.resueltoEn = ahora;
    }

    public UUID getId() { return id; }
    public UUID getPostulacionId() { return postulacionId; }
    public UUID getCuadroId() { return cuadroId; }
    public String getFundamento() { return fundamento; }
    public Estado getEstado() { return estado; }
    public Instant getPresentadoEn() { return presentadoEn; }
    public String getRespuesta() { return respuesta; }
    public UUID getResueltoPor() { return resueltoPor; }
    public Instant getResueltoEn() { return resueltoEn; }
    public BigDecimal getPuntajeExpedienteCorregido() { return puntajeExpedienteCorregido; }
}
