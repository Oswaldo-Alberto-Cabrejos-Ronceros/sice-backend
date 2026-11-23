package pe.gob.dreica.sice.nombramiento.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Declaración de un miembro del Comité sobre un pariente o vínculo, para detectar conflictos de interés. */
@Entity
@Table(name = "vinculo_declarado")
public class VinculoDeclarado {

    @Id
    private UUID id;
    private UUID miembroId;
    private String dniPariente;
    private String apellidos;
    private String parentesco;
    private Instant declaradoEn;

    protected VinculoDeclarado() {
    }

    public VinculoDeclarado(UUID miembroId, String dniPariente, String apellidos, String parentesco, Instant ahora) {
        this.id = UUID.randomUUID();
        this.miembroId = miembroId;
        this.dniPariente = dniPariente;
        this.apellidos = apellidos == null ? null : apellidos.trim().toUpperCase();
        this.parentesco = parentesco;
        this.declaradoEn = ahora;
    }

    public UUID getId() { return id; }
    public UUID getMiembroId() { return miembroId; }
    public String getDniPariente() { return dniPariente; }
    public String getApellidos() { return apellidos; }
    public String getParentesco() { return parentesco; }
    public Instant getDeclaradoEn() { return declaradoEn; }
}
