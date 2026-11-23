package pe.gob.dreica.sice.tramite.dominio;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnTransformer;

@Entity
@Table(name = "requisito_documental")
public class RequisitoDocumental {

    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tipo_tramite_id")
    private TipoTramite tipoTramite;
    private String codigo;
    private String nombre;
    private String descripcion;
    private boolean obligatorio;
    /** Condición declarativa en JSON (ver {@link EvaluadorCondiciones}); {@code null} = siempre aplica. */
    @ColumnTransformer(write = "?::jsonb")
    private String condicion;
    private int orden;
    /** Servicio externo que puede verificarlo (RENIEC, SUNEDU...); {@code null} = solo revisión humana. */
    private String servicioVerificacion;

    protected RequisitoDocumental() {
    }

    public RequisitoDocumental(TipoTramite tipoTramite, String codigo, String nombre, String descripcion,
            boolean obligatorio, String condicion, int orden, String servicioVerificacion) {
        this.id = UUID.randomUUID();
        this.tipoTramite = tipoTramite;
        this.codigo = codigo;
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.obligatorio = obligatorio;
        this.condicion = condicion;
        this.orden = orden;
        this.servicioVerificacion = servicioVerificacion;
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

    public boolean isObligatorio() {
        return obligatorio;
    }

    public String getCondicion() {
        return condicion;
    }

    public int getOrden() {
        return orden;
    }

    public String getServicioVerificacion() {
        return servicioVerificacion;
    }
}
