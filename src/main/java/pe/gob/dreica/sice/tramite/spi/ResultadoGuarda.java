package pe.gob.dreica.sice.tramite.spi;

public record ResultadoGuarda(boolean permitida, String motivo) {

    public static ResultadoGuarda permitir() {
        return new ResultadoGuarda(true, null);
    }

    public static ResultadoGuarda bloquear(String motivo) {
        return new ResultadoGuarda(false, motivo);
    }
}
