package pe.gob.dreica.sice.nombramiento.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.compartido.json.JsonCanonico;
import pe.gob.dreica.sice.organizacion.UnidadPlazo;

@Entity
@Table(name = "convocatoria")
public class Convocatoria {

    public enum Fase { INSCRIPCION, EXAMEN, EVALUACION, RECLAMOS, ADJUDICACION, CERRADA }

    @Id
    private UUID id;
    private String codigo;
    private String nombre;
    private int anio;
    @Enumerated(EnumType.STRING)
    private Fase fase;
    private BigDecimal notaMinima;
    private BigDecimal pesoExamen;
    private BigDecimal pesoExpediente;
    private BigDecimal bonifDiscapacidad;
    private BigDecimal bonifFfaa;
    /** JSON con la lista de sedes del examen. */
    private String sedesExamen;
    private Instant fechaExamen;
    private int plazoReclamosCantidad;
    @Enumerated(EnumType.STRING)
    private UnidadPlazo plazoReclamosUnidad;
    private Instant reclamosHasta;
    private int duracionTurnoMin;
    private int tiempoConfirmacionSeg;
    private int turnosSimultaneos;
    private int trasladoMin;
    private int trasladoMax;
    private Instant inicioAdjudicacion;
    private Instant adjudicacionIniciadaEn;
    private Instant creadoEn;
    @Version
    private long version;

    protected Convocatoria() {
    }

    public Convocatoria(String codigo, String nombre, int anio, Parametros p, Instant ahora) {
        this.id = UUID.randomUUID();
        this.codigo = codigo;
        this.nombre = nombre;
        this.anio = anio;
        this.fase = Fase.INSCRIPCION;
        this.creadoEn = ahora;
        aplicar(p);
    }

    public void actualizarParametros(Parametros p) {
        if (fase == Fase.ADJUDICACION || fase == Fase.CERRADA) {
            throw new ConflictoException("convocatoria-en-adjudicacion",
                    "No se pueden cambiar los parámetros durante o después de la adjudicación.");
        }
        aplicar(p);
    }

    private void aplicar(Parametros p) {
        this.notaMinima = p.notaMinima();
        this.pesoExamen = p.pesoExamen();
        this.pesoExpediente = p.pesoExpediente();
        this.bonifDiscapacidad = p.bonifDiscapacidad();
        this.bonifFfaa = p.bonifFfaa();
        this.sedesExamen = JsonCanonico.escribir(p.sedesExamen());
        this.fechaExamen = p.fechaExamen();
        this.plazoReclamosCantidad = p.plazoReclamosCantidad();
        this.plazoReclamosUnidad = p.plazoReclamosUnidad();
        this.duracionTurnoMin = p.duracionTurnoMin();
        this.tiempoConfirmacionSeg = p.tiempoConfirmacionSeg();
        this.turnosSimultaneos = p.turnosSimultaneos();
        this.trasladoMin = p.trasladoMin();
        this.trasladoMax = p.trasladoMax();
        this.inicioAdjudicacion = p.inicioAdjudicacion();
    }

    public void exigirFase(Fase... permitidas) {
        for (Fase f : permitidas) {
            if (fase == f) {
                return;
            }
        }
        throw new ConflictoException("fase-incorrecta", "La convocatoria está en la fase " + fase
                + "; esta acción corresponde a " + List.of(permitidas) + ".");
    }

    /** Solo avanza a la fase siguiente: el concurso no retrocede. */
    public void avanzarA(Fase nueva) {
        if (nueva.ordinal() != fase.ordinal() + 1) {
            throw new ConflictoException("fase-incorrecta", "No se puede pasar de " + fase + " a " + nueva + ".");
        }
        this.fase = nueva;
    }

    public void abrirReclamos(Instant hasta) {
        avanzarA(Fase.RECLAMOS);
        this.reclamosHasta = hasta;
    }

    public void marcarInicioAdjudicacion(Instant ahora) {
        exigirFase(Fase.ADJUDICACION);
        if (adjudicacionIniciadaEn != null) {
            throw new ConflictoException("adjudicacion-iniciada", "La adjudicación ya fue iniciada.");
        }
        this.adjudicacionIniciadaEn = ahora;
    }

    @SuppressWarnings("unchecked")
    public List<String> sedes() {
        Object lista = JsonCanonico.leerMapa("{\"s\":" + sedesExamen + "}").get("s");
        return lista instanceof List<?> l ? (List<String>) l : List.of();
    }

    public record Parametros(BigDecimal notaMinima, BigDecimal pesoExamen, BigDecimal pesoExpediente,
            BigDecimal bonifDiscapacidad, BigDecimal bonifFfaa, List<String> sedesExamen, Instant fechaExamen,
            int plazoReclamosCantidad, UnidadPlazo plazoReclamosUnidad, int duracionTurnoMin,
            int tiempoConfirmacionSeg, int turnosSimultaneos, int trasladoMin, int trasladoMax,
            Instant inicioAdjudicacion) {
    }

    public UUID getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
    public int getAnio() { return anio; }
    public Fase getFase() { return fase; }
    public BigDecimal getNotaMinima() { return notaMinima; }
    public BigDecimal getPesoExamen() { return pesoExamen; }
    public BigDecimal getPesoExpediente() { return pesoExpediente; }
    public BigDecimal getBonifDiscapacidad() { return bonifDiscapacidad; }
    public BigDecimal getBonifFfaa() { return bonifFfaa; }
    public Instant getFechaExamen() { return fechaExamen; }
    public int getPlazoReclamosCantidad() { return plazoReclamosCantidad; }
    public UnidadPlazo getPlazoReclamosUnidad() { return plazoReclamosUnidad; }
    public Instant getReclamosHasta() { return reclamosHasta; }
    public int getDuracionTurnoMin() { return duracionTurnoMin; }
    public int getTiempoConfirmacionSeg() { return tiempoConfirmacionSeg; }
    public int getTurnosSimultaneos() { return turnosSimultaneos; }
    public int getTrasladoMin() { return trasladoMin; }
    public int getTrasladoMax() { return trasladoMax; }
    public Instant getInicioAdjudicacion() { return inicioAdjudicacion; }
    public Instant getAdjudicacionIniciadaEn() { return adjudicacionIniciadaEn; }
    public Instant getCreadoEn() { return creadoEn; }
}
