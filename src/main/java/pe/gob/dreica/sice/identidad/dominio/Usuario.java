package pe.gob.dreica.sice.identidad.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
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
@Table(name = "usuario")
public class Usuario {

    @Id
    private UUID id;
    private String dni;
    private String nombres;
    private String apellidos;
    private String correo;
    private String celular;
    private String hashContrasena;
    private boolean activo;
    private int intentosFallidos;
    private Instant bloqueadoHasta;
    private UUID unidadOrganicaId;
    private Instant creadoEn;
    @Version
    private long version;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "usuario_rol",
            joinColumns = @JoinColumn(name = "usuario_id"),
            inverseJoinColumns = @JoinColumn(name = "rol_id"))
    private Set<Rol> roles = new HashSet<>();

    protected Usuario() {
    }

    public Usuario(String dni, String nombres, String apellidos, String correo, String celular,
            String hashContrasena, UUID unidadOrganicaId, Instant creadoEn) {
        this.id = UUID.randomUUID();
        this.dni = dni;
        this.nombres = nombres;
        this.apellidos = apellidos;
        this.correo = correo;
        this.celular = celular;
        this.hashContrasena = hashContrasena;
        this.unidadOrganicaId = unidadOrganicaId;
        this.activo = true;
        this.creadoEn = creadoEn;
    }

    public boolean estaBloqueado(Instant ahora) {
        return bloqueadoHasta != null && bloqueadoHasta.isAfter(ahora);
    }

    /** Devuelve {@code true} si este fallo provocó el bloqueo temporal de la cuenta. */
    public boolean registrarFallo(Instant ahora, int maximoIntentos, Duration duracionBloqueo) {
        intentosFallidos++;
        if (intentosFallidos >= maximoIntentos) {
            bloqueadoHasta = ahora.plus(duracionBloqueo);
            intentosFallidos = 0;
            return true;
        }
        return false;
    }

    public void registrarExito() {
        intentosFallidos = 0;
        bloqueadoHasta = null;
    }

    public void reemplazarRoles(Set<Rol> nuevos) {
        roles.clear();
        roles.addAll(nuevos);
    }

    public void cambiarEstado(boolean activo) {
        this.activo = activo;
    }

    public Set<String> codigosRol() {
        var codigos = new TreeSet<String>();
        roles.forEach(r -> codigos.add(r.getCodigo()));
        return codigos;
    }

    public Set<String> permisos() {
        var codigos = new TreeSet<String>();
        roles.forEach(r -> r.getPermisos().forEach(p -> codigos.add(p.getCodigo())));
        return codigos;
    }

    public String nombreCompleto() {
        return nombres + " " + apellidos;
    }

    public UUID getId() {
        return id;
    }

    public String getDni() {
        return dni;
    }

    public String getNombres() {
        return nombres;
    }

    public String getApellidos() {
        return apellidos;
    }

    public String getCorreo() {
        return correo;
    }

    public String getCelular() {
        return celular;
    }

    public String getHashContrasena() {
        return hashContrasena;
    }

    public boolean isActivo() {
        return activo;
    }

    public int getIntentosFallidos() {
        return intentosFallidos;
    }

    public Instant getBloqueadoHasta() {
        return bloqueadoHasta;
    }

    public UUID getUnidadOrganicaId() {
        return unidadOrganicaId;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Set<Rol> getRoles() {
        return roles;
    }
}
