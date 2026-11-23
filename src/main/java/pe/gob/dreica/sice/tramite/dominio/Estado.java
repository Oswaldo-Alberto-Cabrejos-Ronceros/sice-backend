package pe.gob.dreica.sice.tramite.dominio;

import java.util.UUID;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "estado")
public class Estado {

    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tipo_tramite_id")
    private TipoTramite tipoTramite;
    private String codigo;
    private String nombre;
    private boolean esInicial;
    private boolean esFinal;
    /** Visible con su nombre en la consulta pública; si no, se muestra "En trámite". */
    private boolean publico;
    /** El expediente espera una acción del solicitante (borrador, observado): no aparece en bandejas internas. */
    private boolean atiendeSolicitante;
    private int orden;
    @Embedded
    private PlazoSla plazo;

    protected Estado() {
    }

    public Estado(TipoTramite tipoTramite, String codigo, String nombre, boolean esInicial, boolean esFinal,
            boolean publico, boolean atiendeSolicitante, int orden, PlazoSla plazo) {
        this.id = UUID.randomUUID();
        this.tipoTramite = tipoTramite;
        this.codigo = codigo;
        this.nombre = nombre;
        this.esInicial = esInicial;
        this.esFinal = esFinal;
        this.publico = publico;
        this.atiendeSolicitante = atiendeSolicitante;
        this.orden = orden;
        this.plazo = plazo;
    }

    public UUID getId() {
        return id;
    }

    public TipoTramite getTipoTramite() {
        return tipoTramite;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public boolean isEsInicial() {
        return esInicial;
    }

    public boolean isEsFinal() {
        return esFinal;
    }

    public boolean isPublico() {
        return publico;
    }

    public boolean isAtiendeSolicitante() {
        return atiendeSolicitante;
    }

    public int getOrden() {
        return orden;
    }

    public PlazoSla getPlazo() {
        return plazo == null ? new PlazoSla(null, null, null) : plazo;
    }
}
