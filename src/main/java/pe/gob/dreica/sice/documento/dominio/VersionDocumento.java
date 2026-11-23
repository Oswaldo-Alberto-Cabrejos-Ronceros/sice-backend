package pe.gob.dreica.sice.documento.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Las versiones no se modifican ni se borran: una corrección es una versión nueva. */
@Entity
@Immutable
@Table(name = "version_documento")
public class VersionDocumento {

    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "documento_id")
    private Documento documento;
    private int numero;
    private String nombreArchivo;
    private long tamano;
    private String sha256;
    /** Ruta relativa en el almacén; nunca deriva del nombre que envió el usuario. */
    private String ruta;
    private UUID cargadoPor;
    private Instant cargadoEn;

    protected VersionDocumento() {
    }

    VersionDocumento(Documento documento, int numero, String nombreArchivo, long tamano, String sha256, String ruta,
            UUID cargadoPor, Instant cargadoEn) {
        this.id = UUID.randomUUID();
        this.documento = documento;
        this.numero = numero;
        this.nombreArchivo = nombreArchivo;
        this.tamano = tamano;
        this.sha256 = sha256;
        this.ruta = ruta;
        this.cargadoPor = cargadoPor;
        this.cargadoEn = cargadoEn;
    }

    public UUID getId() {
        return id;
    }

    public Documento getDocumento() {
        return documento;
    }

    public int getNumero() {
        return numero;
    }

    public String getNombreArchivo() {
        return nombreArchivo;
    }

    public long getTamano() {
        return tamano;
    }

    public String getSha256() {
        return sha256;
    }

    public String getRuta() {
        return ruta;
    }

    public UUID getCargadoPor() {
        return cargadoPor;
    }

    public Instant getCargadoEn() {
        return cargadoEn;
    }
}
