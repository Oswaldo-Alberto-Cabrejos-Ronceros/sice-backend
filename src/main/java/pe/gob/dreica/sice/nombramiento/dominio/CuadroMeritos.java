package pe.gob.dreica.sice.nombramiento.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cuadro_meritos")
public class CuadroMeritos {

    public enum Tipo { PRELIMINAR, DEFINITIVO }

    @Id
    private UUID id;
    private UUID convocatoriaId;
    @Enumerated(EnumType.STRING)
    private Tipo tipo;
    private Instant publicadoEn;
    private UUID publicadoPor;
    /** SHA-256 del contenido publicado: cualquier ciudadano puede comprobar que no se alteró. */
    private String hash;

    protected CuadroMeritos() {
    }

    public CuadroMeritos(UUID convocatoriaId, Tipo tipo, Instant publicadoEn, UUID publicadoPor, String hash) {
        this.id = UUID.randomUUID();
        this.convocatoriaId = convocatoriaId;
        this.tipo = tipo;
        this.publicadoEn = publicadoEn;
        this.publicadoPor = publicadoPor;
        this.hash = hash;
    }

    public UUID getId() { return id; }
    public UUID getConvocatoriaId() { return convocatoriaId; }
    public Tipo getTipo() { return tipo; }
    public Instant getPublicadoEn() { return publicadoEn; }
    public UUID getPublicadoPor() { return publicadoPor; }
    public String getHash() { return hash; }
}
