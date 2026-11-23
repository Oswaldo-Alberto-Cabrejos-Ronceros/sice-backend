package pe.gob.dreica.sice.tramite.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import pe.gob.dreica.sice.organizacion.UnidadPlazo;

@Embeddable
public class PlazoSla {

    @Column(name = "plazo_cantidad")
    private Integer cantidad;
    @Enumerated(EnumType.STRING)
    @Column(name = "plazo_unidad")
    private UnidadPlazo unidad;
    /** Con cuánta anticipación (en la misma unidad) se envía el recordatorio. */
    @Column(name = "plazo_alerta_previa")
    private Integer alertaPrevia;

    protected PlazoSla() {
    }

    public PlazoSla(Integer cantidad, UnidadPlazo unidad, Integer alertaPrevia) {
        this.cantidad = cantidad;
        this.unidad = unidad;
        this.alertaPrevia = alertaPrevia;
    }

    public boolean definido() {
        return cantidad != null && unidad != null;
    }

    public Integer getCantidad() {
        return cantidad;
    }

    public UnidadPlazo getUnidad() {
        return unidad;
    }

    public Integer getAlertaPrevia() {
        return alertaPrevia;
    }
}
