package pe.gob.dreica.sice.nombramiento.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Resultado de una consulta a la PIDE para un documento. Cada verificación es un registro nuevo (historial). */
@Entity
@Immutable
@Table(name = "verificacion_documento")
public class VerificacionDocumento {

    /** VERDE coincide · AMARILLO inconsistencia menor · ROJO no coincide/no existe · GRIS sin servicio (manual). */
    public enum Semaforo { VERDE, AMARILLO, ROJO, GRIS }

    @Id
    private UUID id;
    private UUID postulacionId;
    private String requisitoCodigo;
    private UUID versionDocumentoId;
    private String servicio;
    @Enumerated(EnumType.STRING)
    private Semaforo resultado;
    private String detalle;
    private Instant verificadoEn;

    protected VerificacionDocumento() {
    }

    public VerificacionDocumento(UUID postulacionId, String requisitoCodigo, UUID versionDocumentoId, String servicio,
            Semaforo resultado, String detalle, Instant verificadoEn) {
        this.id = UUID.randomUUID();
        this.postulacionId = postulacionId;
        this.requisitoCodigo = requisitoCodigo;
        this.versionDocumentoId = versionDocumentoId;
        this.servicio = servicio;
        this.resultado = resultado;
        this.detalle = detalle;
        this.verificadoEn = verificadoEn;
    }

    public UUID getId() { return id; }
    public UUID getPostulacionId() { return postulacionId; }
    public String getRequisitoCodigo() { return requisitoCodigo; }
    public UUID getVersionDocumentoId() { return versionDocumentoId; }
    public String getServicio() { return servicio; }
    public Semaforo getResultado() { return resultado; }
    public String getDetalle() { return detalle; }
    public Instant getVerificadoEn() { return verificadoEn; }
}
