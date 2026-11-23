package pe.gob.dreica.sice.tramite.dominio;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "transicion")
public class Transicion {

    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tipo_tramite_id")
    private TipoTramite tipoTramite;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "origen_id")
    private Estado origen;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destino_id")
    private Estado destino;
    private String codigoAccion;
    private String nombre;
    private String permisoRequerido;
    /** Solo el solicitante del expediente puede ejecutarla (p. ej. subsanar). */
    private boolean soloSolicitante;
    private boolean requiereChecklistCompleto;
    private boolean requiereComentario;
    private boolean emiteCargo;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hito_id")
    private Hito hito;
    private int orden;

    protected Transicion() {
    }

    public Transicion(TipoTramite tipoTramite, Estado origen, Estado destino, String codigoAccion, String nombre,
            String permisoRequerido, boolean soloSolicitante, boolean requiereChecklistCompleto,
            boolean requiereComentario, boolean emiteCargo, Hito hito, int orden) {
        this.id = UUID.randomUUID();
        this.tipoTramite = tipoTramite;
        this.origen = origen;
        this.destino = destino;
        this.codigoAccion = codigoAccion;
        this.nombre = nombre;
        this.permisoRequerido = permisoRequerido;
        this.soloSolicitante = soloSolicitante;
        this.requiereChecklistCompleto = requiereChecklistCompleto;
        this.requiereComentario = requiereComentario;
        this.emiteCargo = emiteCargo;
        this.hito = hito;
        this.orden = orden;
    }

    public UUID getId() {
        return id;
    }

    public Estado getOrigen() {
        return origen;
    }

    public Estado getDestino() {
        return destino;
    }

    public String getCodigoAccion() {
        return codigoAccion;
    }

    public String getNombre() {
        return nombre;
    }

    public String getPermisoRequerido() {
        return permisoRequerido;
    }

    public boolean isSoloSolicitante() {
        return soloSolicitante;
    }

    public boolean isRequiereChecklistCompleto() {
        return requiereChecklistCompleto;
    }

    public boolean isRequiereComentario() {
        return requiereComentario;
    }

    public boolean isEmiteCargo() {
        return emiteCargo;
    }

    public Hito getHito() {
        return hito;
    }

    public int getOrden() {
        return orden;
    }
}
