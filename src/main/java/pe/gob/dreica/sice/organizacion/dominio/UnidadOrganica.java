package pe.gob.dreica.sice.organizacion.dominio;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "unidad_organica")
public class UnidadOrganica {

    @Id
    private UUID id;
    private String codigo;
    private String nombre;
    /** DRE, UGEL u OFICINA. */
    private String tipo;
    private UUID padreId;
    private boolean activa;

    protected UnidadOrganica() {
    }

    public UUID getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public String getTipo() {
        return tipo;
    }

    public UUID getPadreId() {
        return padreId;
    }

    public boolean isActiva() {
        return activa;
    }
}
