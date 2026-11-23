package pe.gob.dreica.sice.identidad.aplicacion;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("sice.seguridad")
public record PropiedadesSeguridad(
        Jwt jwt,
        int maximoIntentos,
        Duration duracionBloqueo,
        Cookie cookieRefresco,
        List<String> origenesPermitidos) {

    public record Jwt(String emisor, Duration duracionAcceso, Duration duracionRefresco,
            String clavePrivada, String clavePublica) {
    }

    /** {@code segura=false} solo en desarrollo local sin HTTPS. */
    public record Cookie(String nombre, boolean segura, String ruta) {
    }
}
