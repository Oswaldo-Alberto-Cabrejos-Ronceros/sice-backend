package pe.gob.dreica.sice.indicadores.dominio;

import java.util.List;

/** Estadística descriptiva simple; devuelve nulo si no hay datos (el tablero muestra "sin datos"). */
public final class Estadisticas {

    private Estadisticas() {
    }

    public static Double media(List<Double> valores) {
        return valores.isEmpty() ? null : redondear(valores.stream().mapToDouble(Double::doubleValue).average().orElse(0));
    }

    public static Double mediana(List<Double> valores) {
        return percentil(valores, 50);
    }

    /** Percentil por el método del rango más cercano. */
    public static Double percentil(List<Double> valores, int p) {
        if (valores.isEmpty()) {
            return null;
        }
        List<Double> ordenados = valores.stream().sorted().toList();
        int rango = (int) Math.ceil(p / 100.0 * ordenados.size());
        return redondear(ordenados.get(Math.max(0, rango - 1)));
    }

    public static Double porcentaje(long parte, long total) {
        return total == 0 ? null : redondear(100.0 * parte / total);
    }

    public static Double variacion(Double antes, Double despues) {
        return antes == null || despues == null || antes == 0 ? null : redondear(100.0 * (despues - antes) / antes);
    }

    static double redondear(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
