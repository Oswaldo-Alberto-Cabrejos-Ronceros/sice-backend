package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pe.gob.dreica.sice.integracion.Coordenada;

@Entity
@Table(name = "institucion_educativa")
public class InstitucionEducativa {

    @Id
    private UUID id;
    private String codigoModular;
    private String nombre;
    private UUID ugelId;
    private String distrito;
    private double latitud;
    private double longitud;
    private boolean zonaRural;

    protected InstitucionEducativa() {
    }

    public InstitucionEducativa(String codigoModular, String nombre, UUID ugelId, String distrito, double latitud,
            double longitud, boolean zonaRural) {
        this.id = UUID.randomUUID();
        this.codigoModular = codigoModular;
        this.nombre = nombre;
        this.ugelId = ugelId;
        this.distrito = distrito;
        this.latitud = latitud;
        this.longitud = longitud;
        this.zonaRural = zonaRural;
    }

    public Coordenada ubicacion() {
        return new Coordenada(latitud, longitud);
    }

    public UUID getId() { return id; }
    public String getCodigoModular() { return codigoModular; }
    public String getNombre() { return nombre; }
    public UUID getUgelId() { return ugelId; }
    public String getDistrito() { return distrito; }
    public double getLatitud() { return latitud; }
    public double getLongitud() { return longitud; }
    public boolean isZonaRural() { return zonaRural; }
}
