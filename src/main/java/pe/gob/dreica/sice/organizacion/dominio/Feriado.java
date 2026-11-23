package pe.gob.dreica.sice.organizacion.dominio;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "feriado")
public class Feriado {

    @Id
    private UUID id;
    private LocalDate fecha;
    private String descripcion;
    /** NACIONAL o REGIONAL. */
    private String ambito;

    protected Feriado() {
    }

    public Feriado(LocalDate fecha, String descripcion, String ambito) {
        this.id = UUID.randomUUID();
        this.fecha = fecha;
        this.descripcion = descripcion;
        this.ambito = ambito;
    }

    public UUID getId() {
        return id;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getAmbito() {
        return ambito;
    }
}
