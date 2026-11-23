package pe.gob.dreica.sice.identidad.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "consentimiento")
public class Consentimiento {

    @Id
    private UUID id;
    private UUID usuarioId;
    private String finalidad;
    private String versionTexto;
    /** Hash del texto aceptado: prueba de qué texto exacto vio el titular. */
    private String hashTexto;
    private Instant otorgadoEn;
    private String ip;
    private Instant revocadoEn;

    protected Consentimiento() {
    }

    public Consentimiento(UUID usuarioId, String finalidad, String versionTexto, String hashTexto,
            Instant otorgadoEn, String ip) {
        this.id = UUID.randomUUID();
        this.usuarioId = usuarioId;
        this.finalidad = finalidad;
        this.versionTexto = versionTexto;
        this.hashTexto = hashTexto;
        this.otorgadoEn = otorgadoEn;
        this.ip = ip;
    }

    public void revocar(Instant ahora) {
        if (revocadoEn == null) {
            revocadoEn = ahora;
        }
    }

    public boolean vigente() {
        return revocadoEn == null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUsuarioId() {
        return usuarioId;
    }

    public String getFinalidad() {
        return finalidad;
    }

    public String getVersionTexto() {
        return versionTexto;
    }

    public String getHashTexto() {
        return hashTexto;
    }

    public Instant getOtorgadoEn() {
        return otorgadoEn;
    }

    public Instant getRevocadoEn() {
        return revocadoEn;
    }
}
