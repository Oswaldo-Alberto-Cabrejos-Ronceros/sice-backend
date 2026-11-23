package pe.gob.dreica.sice.integracion.simulado;

import java.util.concurrent.ThreadLocalRandom;

import pe.gob.dreica.sice.integracion.ServicioExternoNoDisponibleException;

/** Comportamiento común de los adaptadores simulados: latencia de red y servicios caídos. */
abstract class Simulador {

    private final PropiedadesSimulacion propiedades;
    private final String servicio;

    Simulador(PropiedadesSimulacion propiedades, String servicio) {
        this.propiedades = propiedades;
        this.servicio = servicio;
    }

    void simularLlamada() {
        if (propiedades.noDisponibles().contains(servicio)) {
            throw new ServicioExternoNoDisponibleException(servicio, servicio + " no responde (simulado)");
        }
        long maximo = propiedades.latenciaMaxima().toMillis();
        if (maximo > 0) {
            try {
                Thread.sleep(ThreadLocalRandom.current().nextLong(maximo / 4, maximo + 1));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ServicioExternoNoDisponibleException(servicio, "Consulta interrumpida");
            }
        }
    }

    ServicioExternoNoDisponibleException caido() {
        return new ServicioExternoNoDisponibleException(servicio, servicio + " no responde (simulado)");
    }
}
