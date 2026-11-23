package pe.gob.dreica.sice.compartido.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ConfigReloj {

    public static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

    /** Reloj inyectable: permite fijar el tiempo en las pruebas de plazos y SLA. */
    @Bean
    Clock reloj() {
        return Clock.system(ZONA_LIMA);
    }
}
