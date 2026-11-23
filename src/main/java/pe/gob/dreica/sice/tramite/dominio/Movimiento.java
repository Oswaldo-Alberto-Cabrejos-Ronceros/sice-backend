package pe.gob.dreica.sice.tramite.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Registro de la línea de tiempo: cada cambio de estado con su duración (insumo de los KPI). */
@Entity
@Immutable
@Table(name = "movimiento")
public class Movimiento {

    @Id
    private UUID id;
    private UUID expedienteId;
    private String codigoAccion;
    private String estadoOrigen;
    private String estadoDestino;
    private String hito;
    private UUID actorId;
    private Instant ocurridoEn;
    private String comentario;
    private long segundosEnEstadoAnterior;
    /** Vencimiento del estado que se deja: permite medir si la etapa se atendió dentro del plazo. */
    private Instant venciaEn;

    protected Movimiento() {
    }

    public Movimiento(UUID expedienteId, String codigoAccion, String estadoOrigen, String estadoDestino, String hito,
            UUID actorId, Instant ocurridoEn, String comentario, long segundosEnEstadoAnterior, Instant venciaEn) {
        this(expedienteId, codigoAccion, estadoOrigen, estadoDestino, hito, actorId, ocurridoEn, comentario,
                segundosEnEstadoAnterior);
        this.venciaEn = venciaEn;
    }

    public Movimiento(UUID expedienteId, String codigoAccion, String estadoOrigen, String estadoDestino, String hito,
            UUID actorId, Instant ocurridoEn, String comentario, long segundosEnEstadoAnterior) {
        this.id = UUID.randomUUID();
        this.expedienteId = expedienteId;
        this.codigoAccion = codigoAccion;
        this.estadoOrigen = estadoOrigen;
        this.estadoDestino = estadoDestino;
        this.hito = hito;
        this.actorId = actorId;
        this.ocurridoEn = ocurridoEn;
        this.comentario = comentario;
        this.segundosEnEstadoAnterior = segundosEnEstadoAnterior;
    }

    public UUID getId() {
        return id;
    }

    public UUID getExpedienteId() {
        return expedienteId;
    }

    public String getCodigoAccion() {
        return codigoAccion;
    }

    public String getEstadoOrigen() {
        return estadoOrigen;
    }

    public String getEstadoDestino() {
        return estadoDestino;
    }

    public String getHito() {
        return hito;
    }

    public UUID getActorId() {
        return actorId;
    }

    public Instant getOcurridoEn() {
        return ocurridoEn;
    }

    public String getComentario() {
        return comentario;
    }

    public long getSegundosEnEstadoAnterior() {
        return segundosEnEstadoAnterior;
    }

    public Instant getVenciaEn() {
        return venciaEn;
    }
}
