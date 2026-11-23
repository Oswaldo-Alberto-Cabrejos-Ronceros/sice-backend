package pe.gob.dreica.sice.tramite.dominio;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "hito")
public class Hito {

    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tipo_tramite_id")
    private TipoTramite tipoTramite;
    private String codigo;
    private String nombre;
    /** Posición en la secuencia de etapas del proceso (E1 = 1, E2 = 2...). */
    private int orden;

    protected Hito() {
    }

    public Hito(TipoTramite tipoTramite, String codigo, String nombre, int orden) {
        this.id = UUID.randomUUID();
        this.tipoTramite = tipoTramite;
        this.codigo = codigo;
        this.nombre = nombre;
        this.orden = orden;
    }

    public int getOrden() {
        return orden;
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
}
