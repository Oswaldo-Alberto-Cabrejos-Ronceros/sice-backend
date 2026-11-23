package pe.gob.dreica.sice.identidad.dominio;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Permiso atómico. Los endpoints verifican permisos, nunca nombres de rol. */
@Entity
@Table(name = "permiso")
public class Permiso {

    @Id
    private String codigo;
    private String descripcion;
    private String modulo;

    protected Permiso() {
    }

    public String getCodigo() {
        return codigo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getModulo() {
        return modulo;
    }
}
