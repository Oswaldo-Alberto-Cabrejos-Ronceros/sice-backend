package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import pe.gob.dreica.sice.compartido.error.ConflictoException;

@Entity
@Table(name = "plaza")
public class Plaza {

    public enum Estado { VACANTE, RESERVADA, ADJUDICADA }

    @Id
    private UUID id;
    private UUID convocatoriaId;
    private String codigoPlaza;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "institucion_id")
    private InstitucionEducativa institucion;
    private String nivel;
    private String modalidad;
    private String especialidad;
    /** EIB, RELIGIOSA, FRONTERA separados por coma; vacío = plaza regular. */
    private String tipos;
    private String lenguaRequerida;
    @Enumerated(EnumType.STRING)
    private Estado estado;
    /** Bloqueo optimista adicional al pesimista: ninguna actualización concurrente se pierde. */
    @Version
    private long version;

    protected Plaza() {
    }

    public Plaza(UUID convocatoriaId, String codigoPlaza, InstitucionEducativa institucion, String nivel,
            String modalidad, String especialidad, Set<String> tipos, String lenguaRequerida) {
        this.id = UUID.randomUUID();
        this.convocatoriaId = convocatoriaId;
        this.codigoPlaza = codigoPlaza;
        this.institucion = institucion;
        this.nivel = nivel;
        this.modalidad = modalidad;
        this.especialidad = especialidad;
        this.tipos = String.join(",", tipos);
        this.lenguaRequerida = lenguaRequerida;
        this.estado = Estado.VACANTE;
    }

    public void reservar() {
        if (estado != Estado.VACANTE) {
            throw new ConflictoException("plaza-no-disponible", "La plaza ya fue tomada por otro docente.");
        }
        estado = Estado.RESERVADA;
    }

    public void liberar() {
        if (estado == Estado.RESERVADA) {
            estado = Estado.VACANTE;
        }
    }

    public void adjudicar() {
        if (estado != Estado.RESERVADA) {
            throw new ConflictoException("plaza-no-reservada", "La plaza no está reservada a su nombre.");
        }
        estado = Estado.ADJUDICADA;
    }

    public Set<String> tiposPlaza() {
        if (tipos == null || tipos.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(tipos.split(",")).map(String::trim).filter(t -> !t.isEmpty()).collect(Collectors.toSet());
    }

    public UUID getId() { return id; }
    public UUID getConvocatoriaId() { return convocatoriaId; }
    public String getCodigoPlaza() { return codigoPlaza; }
    public InstitucionEducativa getInstitucion() { return institucion; }
    public String getNivel() { return nivel; }
    public String getModalidad() { return modalidad; }
    public String getEspecialidad() { return especialidad; }
    public String getLenguaRequerida() { return lenguaRequerida; }
    public Estado getEstado() { return estado; }
    public long getVersion() { return version; }
}
