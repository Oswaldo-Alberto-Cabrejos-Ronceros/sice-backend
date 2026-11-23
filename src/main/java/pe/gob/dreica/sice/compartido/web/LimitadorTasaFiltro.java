package pe.gob.dreica.sice.compartido.web;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import pe.gob.dreica.sice.compartido.error.ManejadorGlobalErrores;
import tools.jackson.databind.json.JsonMapper;

/**
 * Límite de solicitudes por IP en ventanas fijas de un minuto para rutas expuestas sin sesión.
 * El contador es por IP y por REGLA (no por URL concreta): consultar 500 códigos de expediente distintos
 * cuenta como 500 consultas, lo que frena la enumeración. Se aplica la primera regla que coincide.
 * La IP es la del cliente real: el backend confía en {@code X-Forwarded-For} solo porque detrás del proxy
 * (nginx) no está publicado, y nginx reemplaza esa cabecera en lugar de añadirle lo que envía el cliente.
 * En un despliegue con varias réplicas debe reemplazarse por un límite en el proxy o en Redis.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class LimitadorTasaFiltro extends OncePerRequestFilter {

    private final PropiedadesLimiteTasa propiedades;
    private final Clock reloj;
    private final JsonMapper json = JsonMapper.builder().build();
    private final AntPathMatcher comparador = new AntPathMatcher();
    private final Map<String, Ventana> ventanas = new ConcurrentHashMap<>();

    public LimitadorTasaFiltro(PropiedadesLimiteTasa propiedades, Clock reloj) {
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !propiedades.habilitado() || regla(request).isEmpty();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Regla regla = regla(request).orElseThrow();
        long minuto = reloj.millis() / 60_000;
        String clave = request.getRemoteAddr() + "|" + regla.ruta();
        Ventana ventana = ventanas.compute(clave, (k, v) -> v == null || v.minuto != minuto ? new Ventana(minuto) : v);
        if (ventana.contador.incrementAndGet() > regla.solicitudesPorMinuto()) {
            var pd = ManejadorGlobalErrores.problema(HttpStatus.TOO_MANY_REQUESTS, "limite-solicitudes",
                    "Ha superado el número de solicitudes permitidas. Intente en un minuto.");
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.setHeader("Retry-After", String.valueOf(60 - (reloj.millis() / 1000) % 60));
            json.writeValue(response.getOutputStream(), pd);
            return;
        }
        if (ventanas.size() > 10_000) {
            ventanas.entrySet().removeIf(e -> e.getValue().minuto != minuto);
        }
        chain.doFilter(request, response);
    }

    private Optional<Regla> regla(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return propiedades.reglas().stream().filter(r -> comparador.match(r.ruta(), uri)).findFirst();
    }

    private static final class Ventana {
        final long minuto;
        final AtomicInteger contador = new AtomicInteger();

        Ventana(long minuto) {
            this.minuto = minuto;
        }
    }

    public record Regla(String ruta, int solicitudesPorMinuto) {
    }

    @ConfigurationProperties("sice.limite-tasa")
    public record PropiedadesLimiteTasa(boolean habilitado, List<Regla> reglas) {
        public PropiedadesLimiteTasa {
            reglas = reglas == null ? List.of() : List.copyOf(reglas);
        }
    }
}
