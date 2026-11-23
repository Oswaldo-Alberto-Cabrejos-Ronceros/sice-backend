package pe.gob.dreica.sice.integracion.simulado;

import java.time.Duration;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param latenciaMaxima demora aleatoria de cada llamada para imitar la red (0 en pruebas).
 * @param noDisponibles  servicios que responden como caídos (p. ej. MINSA) para probar el plan B.
 * @param mostrarCodigo  devuelve el código de firma en la respuesta (solo dev/test: no hay SMS real).
 */
@ConfigurationProperties("sice.integracion.simulado")
public record PropiedadesSimulacion(Duration latenciaMaxima, Set<String> noDisponibles, boolean mostrarCodigo) {

    public PropiedadesSimulacion {
        latenciaMaxima = latenciaMaxima == null ? Duration.ZERO : latenciaMaxima;
        noDisponibles = noDisponibles == null ? Set.of() : noDisponibles;
    }
}
