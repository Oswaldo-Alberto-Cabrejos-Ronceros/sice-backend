package pe.gob.dreica.sice.identidad.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Token de refresco. Solo se guarda su hash: una fuga de la tabla no permite suplantar sesiones. */
@Entity
@Table(name = "sesion_refresco")
public class SesionRefresco {

    @Id
    private UUID id;
    private UUID usuarioId;
    private String hashToken;
    private Instant emitidoEn;
    private Instant expiraEn;
    private Instant revocadoEn;
    private String ip;

    protected SesionRefresco() {
    }

    public SesionRefresco(UUID usuarioId, String hashToken, Instant emitidoEn, Instant expiraEn, String ip) {
        this.id = UUID.randomUUID();
        this.usuarioId = usuarioId;
        this.hashToken = hashToken;
        this.emitidoEn = emitidoEn;
        this.expiraEn = expiraEn;
        this.ip = ip;
    }

    public boolean vigente(Instant ahora) {
        return revocadoEn == null && expiraEn.isAfter(ahora);
    }

    public void revocar(Instant ahora) {
        if (revocadoEn == null) {
            revocadoEn = ahora;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getUsuarioId() {
        return usuarioId;
    }

    public Instant getExpiraEn() {
        return expiraEn;
    }
}
