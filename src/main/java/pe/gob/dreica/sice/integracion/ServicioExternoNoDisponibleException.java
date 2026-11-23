package pe.gob.dreica.sice.integracion;

/** El servicio externo no respondió o está caído. Quien llama decide el plan B (p. ej. verificación manual). */
public class ServicioExternoNoDisponibleException extends RuntimeException {

    private final String servicio;

    public ServicioExternoNoDisponibleException(String servicio, String mensaje) {
        super(mensaje);
        this.servicio = servicio;
    }

    public String servicio() {
        return servicio;
    }
}
