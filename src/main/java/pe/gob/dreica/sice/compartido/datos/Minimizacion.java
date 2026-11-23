package pe.gob.dreica.sice.compartido.datos;

/** Minimización de datos personales para publicaciones y datos abiertos (Ley 29733). */
public final class Minimizacion {

    private Minimizacion() {
    }

    /** 12345678 → ****5678 */
    public static String dni(String dni) {
        if (dni == null || dni.length() < 4) {
            return "****";
        }
        return "****" + dni.substring(dni.length() - 4);
    }
}
