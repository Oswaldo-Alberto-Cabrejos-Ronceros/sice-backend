package pe.gob.dreica.sice.nombramiento.dominio;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "orden_merito")
public class OrdenMerito {

    @Id
    private UUID id;
    private UUID cuadroId;
    private UUID postulacionId;
    private int puesto;
    private BigDecimal puntajeExamen;
    private BigDecimal puntajeExpediente;
    private BigDecimal bonificacionPct;
    private BigDecimal puntajeTotal;

    protected OrdenMerito() {
    }

    public OrdenMerito(UUID cuadroId, UUID postulacionId, int puesto, CalculadoraPuntaje.Puntaje p) {
        this.id = UUID.randomUUID();
        this.cuadroId = cuadroId;
        this.postulacionId = postulacionId;
        this.puesto = puesto;
        this.puntajeExamen = p.examen();
        this.puntajeExpediente = p.expediente();
        this.bonificacionPct = p.bonificacionPct();
        this.puntajeTotal = p.total();
    }

    public UUID getId() { return id; }
    public UUID getCuadroId() { return cuadroId; }
    public UUID getPostulacionId() { return postulacionId; }
    public int getPuesto() { return puesto; }
    public BigDecimal getPuntajeExamen() { return puntajeExamen; }
    public BigDecimal getPuntajeExpediente() { return puntajeExpediente; }
    public BigDecimal getBonificacionPct() { return bonificacionPct; }
    public BigDecimal getPuntajeTotal() { return puntajeTotal; }
}
