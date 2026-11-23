package pe.gob.dreica.sice.tramite.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.ColumnTransformer;

@Entity
@Table(name = "expediente")
public class Expediente {

    @Id
    private UUID id;
    private String codigo;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tipo_tramite_id")
    private TipoTramite tipoTramite;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "estado_id")
    private Estado estado;
    private String asunto;
    private UUID solicitanteId;
    private UUID unidadActualId;
    private UUID responsableActualId;
    @ColumnTransformer(write = "?::jsonb")
    private String atributos;
    private Instant abiertoEn;
    private Instant ingresoEstadoEn;
    private Instant venceEn;
    private Instant cerradoEn;
    @Version
    private long version;

    protected Expediente() {
    }

    public Expediente(String codigo, TipoTramite tipoTramite, String asunto, UUID solicitanteId, String atributos,
            Instant ahora, Instant venceEn) {
        this.id = UUID.randomUUID();
        this.codigo = codigo;
        this.tipoTramite = tipoTramite;
        this.estado = tipoTramite.estadoInicial();
        this.asunto = asunto;
        this.solicitanteId = solicitanteId;
        this.unidadActualId = tipoTramite.getUnidadInicialId();
        this.atributos = atributos;
        this.abiertoEn = ahora;
        this.ingresoEstadoEn = ahora;
        this.venceEn = venceEn;
    }

    /** Cambia de estado y devuelve cuánto tiempo estuvo en el estado anterior. */
    public Duration transitar(Transicion transicion, Instant ahora, Instant nuevoVencimiento) {
        if (cerrado()) {
            throw new IllegalStateException("El expediente " + codigo + " está cerrado");
        }
        if (!transicion.getOrigen().getId().equals(estado.getId())) {
            throw new IllegalStateException("La transición no parte del estado actual");
        }
        Duration enEstado = Duration.between(ingresoEstadoEn, ahora);
        this.estado = transicion.getDestino();
        this.ingresoEstadoEn = ahora;
        if (estado.isEsFinal()) {
            this.cerradoEn = ahora;
            this.venceEn = null;
        } else {
            this.venceEn = nuevoVencimiento;
        }
        return enEstado;
    }

    public void derivar(UUID aUnidadId, UUID aUsuarioId) {
        this.unidadActualId = aUnidadId;
        this.responsableActualId = aUsuarioId;
    }

    public void asignarResponsable(UUID usuarioId) {
        this.responsableActualId = usuarioId;
    }

    public void reemplazarAtributos(String atributosJson) {
        this.atributos = atributosJson;
    }

    public boolean cerrado() {
        return cerradoEn != null;
    }

    public boolean vencido(Instant ahora) {
        return venceEn != null && venceEn.isBefore(ahora);
    }

    public UUID getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public TipoTramite getTipoTramite() {
        return tipoTramite;
    }

    public Estado getEstado() {
        return estado;
    }

    public String getAsunto() {
        return asunto;
    }

    public UUID getSolicitanteId() {
        return solicitanteId;
    }

    public UUID getUnidadActualId() {
        return unidadActualId;
    }

    public UUID getResponsableActualId() {
        return responsableActualId;
    }

    public String getAtributos() {
        return atributos;
    }

    public Instant getAbiertoEn() {
        return abiertoEn;
    }

    public Instant getIngresoEstadoEn() {
        return ingresoEstadoEn;
    }

    public Instant getVenceEn() {
        return venceEn;
    }

    public Instant getCerradoEn() {
        return cerradoEn;
    }
}
