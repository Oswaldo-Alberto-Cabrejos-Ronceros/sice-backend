package pe.gob.dreica.sice.transparencia.aplicacion;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import pe.gob.dreica.sice.compartido.config.ConfigReloj;
import pe.gob.dreica.sice.transparencia.EstadisticasPublicas;

/**
 * Cuenta las consultas ciudadanas al portal público por día y recurso (sin guardar IP ni datos del visitante).
 * Es el insumo del indicador "consultas ciudadanas" de la variable transparencia.
 */
@Configuration(proxyBeanMethods = false)
public class ContadorConsultas implements WebMvcConfigurer, HandlerInterceptor, EstadisticasPublicas {

    private static final Logger log = LoggerFactory.getLogger(ContadorConsultas.class);
    private final JdbcClient jdbc;
    private final Clock reloj;
    private final CatalogoDatosAbiertos catalogo;

    public ContadorConsultas(JdbcClient jdbc, Clock reloj, CatalogoDatosAbiertos catalogo) {
        this.jdbc = jdbc;
        this.reloj = reloj;
        this.catalogo = catalogo;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/publico/**").excludePathPatterns("/api/publico/**/eventos");
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (!"GET".equals(request.getMethod()) || response.getStatus() >= 400) {
            return;
        }
        String uri = request.getRequestURI();
        String recurso = uri.startsWith("/api/publico/expedientes") ? "consulta-expediente"
                : uri.startsWith("/api/publico/datos-abiertos") && (uri.endsWith(".csv") || uri.endsWith(".json")) ? "descarga-datos-abiertos"
                : uri.startsWith("/api/publico/nombramiento") ? "portal-nombramiento" : null;
        if (recurso == null) {
            return;
        }
        try {
            jdbc.sql("""
                    insert into contador_publico (fecha, recurso, cantidad) values (?, ?, 1)
                    on conflict (fecha, recurso) do update set cantidad = contador_publico.cantidad + 1
                    """).params(LocalDate.now(reloj.withZone(ConfigReloj.ZONA_LIMA)), recurso).update();
        } catch (RuntimeException e) {
            log.warn("No se pudo registrar la consulta pública: {}", e.getMessage());
        }
    }

    @Override
    public Map<String, Long> consultas(LocalDate desde, LocalDate hasta) {
        Map<String, Long> resultado = new LinkedHashMap<>();
        jdbc.sql("select recurso, sum(cantidad) from contador_publico where fecha between ? and ? group by recurso order by recurso")
                .params(desde, hasta).query((rs, i) -> resultado.put(rs.getString(1), rs.getLong(2))).list();
        return resultado;
    }

    @Override
    public int conjuntosPublicados() {
        return catalogo.listar().size();
    }
}
