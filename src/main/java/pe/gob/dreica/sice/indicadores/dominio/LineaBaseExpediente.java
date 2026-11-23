package pe.gob.dreica.sice.indicadores.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;

/**
 * Expediente del proceso manual (AS-IS) transcrito de las fichas físicas: es la medición "antes" de la tesis.
 * Los hitos usan los mismos códigos que el flujo del sistema (E1..E6) para comparar etapa por etapa.
 */
@Entity
@Table(name = "linea_base_expediente")
public class LineaBaseExpediente {

    @Id
    private UUID id;
    private String codigoReferencia;
    private String tipoTramite;
    private Instant abiertoEn;
    private Instant cerradoEn;
    private int observaciones;
    private BigDecimal diasSubsanacion;
    private String fuente;
    private String lote;
    private UUID registradoPor;
    private Instant registradoEn;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "linea_base_hito", joinColumns = @JoinColumn(name = "linea_base_id"))
    @MapKeyColumn(name = "hito")
    @Column(name = "ocurrido_en")
    private Map<String, Instant> hitos = new LinkedHashMap<>();

    protected LineaBaseExpediente() {
    }

    public LineaBaseExpediente(String codigoReferencia, String tipoTramite, Instant abiertoEn, Instant cerradoEn,
            int observaciones, BigDecimal diasSubsanacion, String fuente, Map<String, Instant> hitos, String lote,
            UUID registradoPor, Instant registradoEn) {
        this.id = UUID.randomUUID();
        this.codigoReferencia = codigoReferencia;
        this.tipoTramite = tipoTramite;
        this.abiertoEn = abiertoEn;
        this.cerradoEn = cerradoEn;
        this.observaciones = observaciones;
        this.diasSubsanacion = diasSubsanacion;
        this.fuente = fuente;
        this.hitos.putAll(hitos);
        this.lote = lote;
        this.registradoPor = registradoPor;
        this.registradoEn = registradoEn;
    }

    public UUID getId() { return id; }
    public String getCodigoReferencia() { return codigoReferencia; }
    public String getTipoTramite() { return tipoTramite; }
    public Instant getAbiertoEn() { return abiertoEn; }
    public Instant getCerradoEn() { return cerradoEn; }
    public int getObservaciones() { return observaciones; }
    public BigDecimal getDiasSubsanacion() { return diasSubsanacion; }
    public String getFuente() { return fuente; }
    public String getLote() { return lote; }
    public Map<String, Instant> getHitos() { return hitos; }
}
