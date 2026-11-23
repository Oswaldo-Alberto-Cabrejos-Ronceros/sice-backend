package pe.gob.dreica.sice.auditoria.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/**
 * Eslabón de la cadena. {@code datos} se guarda como texto (no jsonb) porque jsonb reordena claves
 * y el hash debe recalcularse sobre exactamente el mismo texto.
 */
@Entity
@Immutable
@Table(name = "evento_auditoria")
public class EventoAuditoria {

    @Id
    private long secuencia;
    private Instant selloTiempo;
    private UUID actorId;
    private String actorRoles;
    private String ip;
    private String accion;
    private String tipoRecurso;
    private String recursoId;
    private UUID expedienteId;
    private String hito;
    private String datos;
    private String hashPrevio;
    private String hash;

    protected EventoAuditoria() {
    }

    public EventoAuditoria(long secuencia, Instant selloTiempo, UUID actorId, String actorRoles, String ip,
            String accion, String tipoRecurso, String recursoId, UUID expedienteId, String hito, String datos,
            String hashPrevio) {
        this.secuencia = secuencia;
        this.selloTiempo = selloTiempo;
        this.actorId = actorId;
        this.actorRoles = actorRoles;
        this.ip = ip;
        this.accion = accion;
        this.tipoRecurso = tipoRecurso;
        this.recursoId = recursoId;
        this.expedienteId = expedienteId;
        this.hito = hito;
        this.datos = datos;
        this.hashPrevio = hashPrevio;
        this.hash = CalculadoraHash.calcular(this);
    }

    public long getSecuencia() {
        return secuencia;
    }

    public Instant getSelloTiempo() {
        return selloTiempo;
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getActorRoles() {
        return actorRoles;
    }

    public String getIp() {
        return ip;
    }

    public String getAccion() {
        return accion;
    }

    public String getTipoRecurso() {
        return tipoRecurso;
    }

    public String getRecursoId() {
        return recursoId;
    }

    public UUID getExpedienteId() {
        return expedienteId;
    }

    public String getHito() {
        return hito;
    }

    public String getDatos() {
        return datos;
    }

    public String getHashPrevio() {
        return hashPrevio;
    }

    public String getHash() {
        return hash;
    }
}
