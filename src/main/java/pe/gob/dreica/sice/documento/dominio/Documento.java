package pe.gob.dreica.sice.documento.dominio;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "documento")
public class Documento {

    @Id
    private UUID id;
    private UUID expedienteId;
    private String requisitoCodigo;
    private boolean generado;
    private int versionVigente;
    private Instant creadoEn;
    @Version
    private long version;

    @OneToMany(mappedBy = "documento", cascade = CascadeType.ALL)
    @OrderBy("numero desc")
    private List<VersionDocumento> versiones = new ArrayList<>();

    protected Documento() {
    }

    public Documento(UUID expedienteId, String requisitoCodigo, boolean generado, Instant creadoEn) {
        this.id = UUID.randomUUID();
        this.expedienteId = expedienteId;
        this.requisitoCodigo = requisitoCodigo;
        this.generado = generado;
        this.creadoEn = creadoEn;
    }

    public VersionDocumento agregarVersion(String nombreArchivo, long tamano, String sha256, String ruta,
            UUID cargadoPor, Instant cargadoEn) {
        versionVigente++;
        var v = new VersionDocumento(this, versionVigente, nombreArchivo, tamano, sha256, ruta, cargadoPor, cargadoEn);
        versiones.add(0, v);
        return v;
    }

    public UUID getId() {
        return id;
    }

    public UUID getExpedienteId() {
        return expedienteId;
    }

    public String getRequisitoCodigo() {
        return requisitoCodigo;
    }

    public boolean isGenerado() {
        return generado;
    }

    public int getVersionVigente() {
        return versionVigente;
    }

    public List<VersionDocumento> getVersiones() {
        return versiones;
    }
}
