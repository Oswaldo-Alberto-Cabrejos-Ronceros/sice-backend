package pe.gob.dreica.sice.nombramiento.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import pe.gob.dreica.sice.compartido.error.ConflictoException;

@Entity
@Table(name = "resolucion")
public class Resolucion {

    public enum Estado { PROYECTADA, PARA_FIRMA, OBSERVADA, FIRMADA }

    @Id
    private UUID id;
    private UUID adjudicacionId;
    private String numero;
    @Enumerated(EnumType.STRING)
    private Estado estado;
    private UUID proyectoVersionId;
    private UUID proyectadaPor;
    private Instant proyectadaEn;
    private String observacion;
    private UUID versionId;
    private String sha256;
    private UUID firmadaPor;
    private Instant firmadaEn;
    private String certificadoSerie;
    private Instant publicadaEn;
    private String escalafonCodigo;
    private Instant escalafonRegistradoEn;
    @Version
    private long version;

    protected Resolucion() {
    }

    public Resolucion(UUID adjudicacionId, String numero, UUID proyectoVersionId, UUID actor, Instant ahora) {
        this.id = UUID.randomUUID();
        this.adjudicacionId = adjudicacionId;
        this.numero = numero;
        this.estado = Estado.PROYECTADA;
        this.proyectoVersionId = proyectoVersionId;
        this.proyectadaPor = actor;
        this.proyectadaEn = ahora;
    }

    public void reproyectar(UUID proyectoVersionId, UUID actor, Instant ahora) {
        exigir(Estado.PROYECTADA, Estado.OBSERVADA);
        this.proyectoVersionId = proyectoVersionId;
        this.proyectadaPor = actor;
        this.proyectadaEn = ahora;
        this.estado = Estado.PROYECTADA;
    }

    public void enviarAFirma() {
        exigir(Estado.PROYECTADA);
        this.estado = Estado.PARA_FIRMA;
    }

    public void devolver(String motivo) {
        exigir(Estado.PARA_FIRMA);
        this.estado = Estado.OBSERVADA;
        this.observacion = motivo;
    }

    public void firmar(UUID versionId, String sha256, UUID director, String certificadoSerie, Instant ahora) {
        exigir(Estado.PARA_FIRMA);
        this.estado = Estado.FIRMADA;
        this.versionId = versionId;
        this.sha256 = sha256;
        this.firmadaPor = director;
        this.certificadoSerie = certificadoSerie;
        this.firmadaEn = ahora;
        this.publicadaEn = ahora;
    }

    public void registrarEscalafon(String codigo, Instant ahora) {
        exigir(Estado.FIRMADA);
        if (escalafonCodigo != null) {
            throw new ConflictoException("escalafon-registrado", "El docente ya fue registrado en el escalafón.");
        }
        this.escalafonCodigo = codigo;
        this.escalafonRegistradoEn = ahora;
    }

    private void exigir(Estado... permitidos) {
        for (Estado e : permitidos) {
            if (estado == e) {
                return;
            }
        }
        throw new ConflictoException("resolucion-estado", "La resolución está en estado " + estado + ".");
    }

    public UUID getId() { return id; }
    public UUID getAdjudicacionId() { return adjudicacionId; }
    public String getNumero() { return numero; }
    public Estado getEstado() { return estado; }
    public UUID getProyectoVersionId() { return proyectoVersionId; }
    public UUID getProyectadaPor() { return proyectadaPor; }
    public Instant getProyectadaEn() { return proyectadaEn; }
    public String getObservacion() { return observacion; }
    public UUID getVersionId() { return versionId; }
    public String getSha256() { return sha256; }
    public UUID getFirmadaPor() { return firmadaPor; }
    public Instant getFirmadaEn() { return firmadaEn; }
    public String getCertificadoSerie() { return certificadoSerie; }
    public Instant getPublicadaEn() { return publicadaEn; }
    public String getEscalafonCodigo() { return escalafonCodigo; }
    public Instant getEscalafonRegistradoEn() { return escalafonRegistradoEn; }
}
