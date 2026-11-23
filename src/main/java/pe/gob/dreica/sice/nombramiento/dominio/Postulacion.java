package pe.gob.dreica.sice.nombramiento.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import pe.gob.dreica.sice.integracion.Coordenada;

/**
 * Datos propios del concurso. El estado del trámite vive en el expediente (motor); aquí se guarda una copia
 * ({@code estadoExpediente}) que se actualiza con cada transición para poder filtrar y ordenar sin consultar al motor.
 */
@Entity
@Table(name = "postulacion")
public class Postulacion {

    public enum EstadoVerificacion { PENDIENTE, EN_CURSO, COMPLETA }

    @Id
    private UUID id;
    private UUID convocatoriaId;
    private UUID usuarioId;
    private UUID expedienteId;
    private String codigoExpediente;
    private String estadoExpediente;
    // Datos de RENIEC (no editables por el postulante)
    private String dni;
    private String nombres;
    private String apellidos;
    private LocalDate fechaNacimiento;
    private String domicilio;
    private double latitud;
    private double longitud;
    // Datos que ingresa el postulante
    private String celular;
    private String correo;
    private String institucionFormacion;
    private int anioEgreso;
    private String especialidad;
    private String nivel;
    private String modalidad;
    private UUID ugelId;
    private String tiposPlaza;
    private boolean discapacidad;
    private boolean licenciadoFfaa;
    private Instant declaracionFirmadaEn;
    // Examen
    private String sedeExamen;
    private Instant fechaExamen;
    private Instant asistioExamenEn;
    private BigDecimal puntajeExamen;
    // Evaluación del expediente
    private BigDecimal puntajeExpediente;
    @Enumerated(EnumType.STRING)
    private EstadoVerificacion verificacionEstado;
    private Instant verificacionActualizadaEn;
    private Instant inscritoEn;
    @Version
    private long version;

    protected Postulacion() {
    }

    public Postulacion(UUID convocatoriaId, UUID usuarioId, DatosPersonales p, DatosPostulacion d, Instant ahora) {
        this.id = UUID.randomUUID();
        this.convocatoriaId = convocatoriaId;
        this.usuarioId = usuarioId;
        this.dni = p.dni();
        this.nombres = p.nombres();
        this.apellidos = p.apellidos();
        this.fechaNacimiento = p.fechaNacimiento();
        this.domicilio = p.domicilio();
        this.latitud = p.ubicacion().latitud();
        this.longitud = p.ubicacion().longitud();
        this.celular = d.celular();
        this.correo = d.correo();
        this.institucionFormacion = d.institucionFormacion();
        this.anioEgreso = d.anioEgreso();
        this.especialidad = d.especialidad();
        this.nivel = d.nivel();
        this.modalidad = d.modalidad();
        this.ugelId = d.ugelId();
        this.tiposPlaza = String.join(",", d.tiposPlaza());
        this.discapacidad = d.discapacidad();
        this.licenciadoFfaa = d.licenciadoFfaa();
        this.declaracionFirmadaEn = ahora;
        this.verificacionEstado = EstadoVerificacion.PENDIENTE;
        this.inscritoEn = ahora;
    }

    public void vincularExpediente(UUID expedienteId, String codigo, String estado) {
        this.expedienteId = expedienteId;
        this.codigoExpediente = codigo;
        this.estadoExpediente = estado;
    }

    public void asignarExamen(String sede, Instant fecha) {
        this.sedeExamen = sede;
        this.fechaExamen = fecha;
    }

    public void registrarAsistencia(Instant ahora) {
        if (asistioExamenEn == null) {
            asistioExamenEn = ahora;
        }
    }

    public void registrarPuntajeExamen(BigDecimal puntaje) {
        this.puntajeExamen = puntaje;
    }

    public void registrarPuntajeExpediente(BigDecimal puntaje) {
        this.puntajeExpediente = puntaje;
    }

    public void actualizarEstadoExpediente(String estado) {
        this.estadoExpediente = estado;
    }

    public void verificacion(EstadoVerificacion estado, Instant ahora) {
        this.verificacionEstado = estado;
        this.verificacionActualizadaEn = ahora;
    }

    public Set<String> tipos() {
        if (tiposPlaza == null || tiposPlaza.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(tiposPlaza.split(",")).map(String::trim).filter(t -> !t.isEmpty()).collect(Collectors.toSet());
    }

    public Coordenada ubicacion() {
        return new Coordenada(latitud, longitud);
    }

    public String nombreCompleto() {
        return nombres + " " + apellidos;
    }

    public record DatosPersonales(String dni, String nombres, String apellidos, LocalDate fechaNacimiento,
            String domicilio, Coordenada ubicacion) {
    }

    public record DatosPostulacion(String celular, String correo, String institucionFormacion, int anioEgreso,
            String especialidad, String nivel, String modalidad, UUID ugelId, Set<String> tiposPlaza,
            boolean discapacidad, boolean licenciadoFfaa) {
    }

    public UUID getId() { return id; }
    public UUID getConvocatoriaId() { return convocatoriaId; }
    public UUID getUsuarioId() { return usuarioId; }
    public UUID getExpedienteId() { return expedienteId; }
    public String getCodigoExpediente() { return codigoExpediente; }
    public String getEstadoExpediente() { return estadoExpediente; }
    public String getDni() { return dni; }
    public String getNombres() { return nombres; }
    public String getApellidos() { return apellidos; }
    public LocalDate getFechaNacimiento() { return fechaNacimiento; }
    public String getDomicilio() { return domicilio; }
    public String getCelular() { return celular; }
    public String getCorreo() { return correo; }
    public String getInstitucionFormacion() { return institucionFormacion; }
    public int getAnioEgreso() { return anioEgreso; }
    public String getEspecialidad() { return especialidad; }
    public String getNivel() { return nivel; }
    public String getModalidad() { return modalidad; }
    public UUID getUgelId() { return ugelId; }
    public boolean isDiscapacidad() { return discapacidad; }
    public boolean isLicenciadoFfaa() { return licenciadoFfaa; }
    public Instant getDeclaracionFirmadaEn() { return declaracionFirmadaEn; }
    public String getSedeExamen() { return sedeExamen; }
    public Instant getFechaExamen() { return fechaExamen; }
    public Instant getAsistioExamenEn() { return asistioExamenEn; }
    public BigDecimal getPuntajeExamen() { return puntajeExamen; }
    public BigDecimal getPuntajeExpediente() { return puntajeExpediente; }
    public EstadoVerificacion getVerificacionEstado() { return verificacionEstado; }
    public Instant getVerificacionActualizadaEn() { return verificacionActualizadaEn; }
    public Instant getInscritoEn() { return inscritoEn; }
}
