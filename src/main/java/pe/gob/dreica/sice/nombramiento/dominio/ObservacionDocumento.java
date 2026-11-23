package pe.gob.dreica.sice.nombramiento.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "observacion_documento")
public class ObservacionDocumento {

    /** BORRADOR la prepara el Comité; ABIERTA se notificó con plazo; SUBSANADA o VENCIDA al cerrar. */
    public enum Estado { BORRADOR, ABIERTA, SUBSANADA, VENCIDA }

    @Id
    private UUID id;
    private UUID postulacionId;
    private String requisitoCodigo;
    private String descripcion;
    @Enumerated(EnumType.STRING)
    private Estado estado;
    private UUID creadaPor;
    private Instant creadaEn;
    private Instant notificadaEn;
    private Instant plazoHasta;
    private Instant subsanadaEn;

    protected ObservacionDocumento() {
    }

    public ObservacionDocumento(UUID postulacionId, String requisitoCodigo, String descripcion, UUID creadaPor,
            Instant ahora) {
        this.id = UUID.randomUUID();
        this.postulacionId = postulacionId;
        this.requisitoCodigo = requisitoCodigo;
        this.descripcion = descripcion;
        this.estado = Estado.BORRADOR;
        this.creadaPor = creadaPor;
        this.creadaEn = ahora;
    }

    public void abrir(Instant ahora, Instant plazoHasta) {
        this.estado = Estado.ABIERTA;
        this.notificadaEn = ahora;
        this.plazoHasta = plazoHasta;
    }

    public void subsanar(Instant ahora) {
        this.estado = Estado.SUBSANADA;
        this.subsanadaEn = ahora;
    }

    public void vencer() {
        this.estado = Estado.VENCIDA;
    }

    public UUID getId() { return id; }
    public UUID getPostulacionId() { return postulacionId; }
    public String getRequisitoCodigo() { return requisitoCodigo; }
    public String getDescripcion() { return descripcion; }
    public Estado getEstado() { return estado; }
    public UUID getCreadaPor() { return creadaPor; }
    public Instant getCreadaEn() { return creadaEn; }
    public Instant getNotificadaEn() { return notificadaEn; }
    public Instant getPlazoHasta() { return plazoHasta; }
    public Instant getSubsanadaEn() { return subsanadaEn; }
}
