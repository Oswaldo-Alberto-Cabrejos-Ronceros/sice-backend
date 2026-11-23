package pe.gob.dreica.sice.identidad.dominio;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "rol")
public class Rol {

    @Id
    private UUID id;
    private String codigo;
    private String nombre;
    private String descripcion;
    /** Los roles del sistema (semilla) no se pueden eliminar. */
    private boolean sistema;
    @Version
    private long version;

    /** Pocos permisos por rol y siempre se necesitan para emitir el token: carga inmediata. */
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "rol_permiso",
            joinColumns = @JoinColumn(name = "rol_id"),
            inverseJoinColumns = @JoinColumn(name = "permiso_codigo"))
    private Set<Permiso> permisos = new HashSet<>();

    protected Rol() {
    }

    public Rol(String codigo, String nombre, String descripcion) {
        this.id = UUID.randomUUID();
        this.codigo = codigo;
        this.nombre = nombre;
        this.descripcion = descripcion;
    }

    public void reemplazarPermisos(Set<Permiso> nuevos) {
        permisos.clear();
        permisos.addAll(nuevos);
    }

    public void actualizar(String nombre, String descripcion) {
        this.nombre = nombre;
        this.descripcion = descripcion;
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

    public String getDescripcion() {
        return descripcion;
    }

    public boolean isSistema() {
        return sistema;
    }

    public Set<Permiso> getPermisos() {
        return permisos;
    }
}
