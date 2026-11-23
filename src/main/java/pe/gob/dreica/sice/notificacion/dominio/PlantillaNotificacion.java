package pe.gob.dreica.sice.notificacion.dominio;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pe.gob.dreica.sice.notificacion.Canal;

/**
 * Texto configurable por tipo de trámite y evento (p. ej. TRANSICION:OBSERVAR). Variables entre llaves:
 * {codigo} {tramite} {estado} {comentario} {venceEn} {nombre} {enlace}. Las desconocidas quedan vacías.
 */
@Entity
@Table(name = "plantilla_notificacion")
public class PlantillaNotificacion {

    private static final Pattern VARIABLE = Pattern.compile("\\{(\\w+)}");

    @Id
    private UUID id;
    /** Nulo = plantilla por defecto para cualquier tipo de trámite. */
    private String tipoTramite;
    private String evento;
    private String asunto;
    private String cuerpo;
    private String canales;
    private boolean activa;
    /** La acción no genera aviso (p. ej. transiciones internas que ya se notifican de otra forma). */
    private boolean silenciada;

    protected PlantillaNotificacion() {
    }

    public String asunto(Map<String, String> variables) {
        return reemplazar(asunto, variables);
    }

    public String cuerpo(Map<String, String> variables) {
        return reemplazar(cuerpo, variables);
    }

    public Set<Canal> canalesConfigurados() {
        var resultado = EnumSet.of(Canal.CASILLA);
        Arrays.stream(canales.split(",")).map(String::trim).filter(c -> !c.isEmpty()).map(Canal::valueOf).forEach(resultado::add);
        return resultado;
    }

    static String reemplazar(String texto, Map<String, String> variables) {
        Matcher m = VARIABLE.matcher(texto);
        var sb = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(sb, Matcher.quoteReplacement(variables.getOrDefault(m.group(1), "")));
        }
        m.appendTail(sb);
        return sb.toString().trim();
    }

    public String getTipoTramite() { return tipoTramite; }
    public String getEvento() { return evento; }
    public boolean isActiva() { return activa; }
    public boolean isSilenciada() { return silenciada; }
}
