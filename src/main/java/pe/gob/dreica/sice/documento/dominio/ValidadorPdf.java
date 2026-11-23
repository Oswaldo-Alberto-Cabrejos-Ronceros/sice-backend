package pe.gob.dreica.sice.documento.dominio;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;

import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;

/**
 * Valida que el contenido sea un PDF por su firma binaria (no por la extensión ni el Content-Type,
 * que el cliente puede falsear) y normaliza el nombre de archivo para mostrarlo.
 */
public final class ValidadorPdf {

    private static final byte[] CABECERA = "%PDF-".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] FIN = "%%EOF".getBytes(StandardCharsets.US_ASCII);

    private ValidadorPdf() {
    }

    public static void validar(byte[] contenido, long tamanoMaximo) {
        if (contenido == null || contenido.length == 0) {
            throw new ReglaNegocioException("archivo-vacio", "El archivo está vacío.");
        }
        if (contenido.length > tamanoMaximo) {
            throw new ReglaNegocioException("archivo-muy-grande",
                    "El archivo supera el tamaño máximo de " + (tamanoMaximo / (1024 * 1024)) + " MB.");
        }
        if (!empiezaCon(contenido, CABECERA)) {
            throw new ReglaNegocioException("formato-no-permitido", "Solo se aceptan archivos PDF.");
        }
        if (!contieneAlFinal(contenido, FIN, 2048)) {
            throw new ReglaNegocioException("pdf-incompleto", "El PDF parece estar dañado o incompleto.");
        }
    }

    public static String normalizarNombre(String original) {
        String base = original == null ? "documento" : original;
        base = base.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1);
        base = Normalizer.normalize(base, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        base = base.replaceAll("[^A-Za-z0-9._ -]", "_").trim();
        if (base.isEmpty() || base.startsWith(".")) {
            base = "documento" + base;
        }
        if (!base.toLowerCase().endsWith(".pdf")) {
            base = base + ".pdf";
        }
        return base.length() > 120 ? base.substring(base.length() - 120) : base;
    }

    private static boolean empiezaCon(byte[] datos, byte[] prefijo) {
        if (datos.length < prefijo.length) {
            return false;
        }
        for (int i = 0; i < prefijo.length; i++) {
            if (datos[i] != prefijo[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean contieneAlFinal(byte[] datos, byte[] patron, int ventana) {
        int inicio = Math.max(0, datos.length - ventana);
        for (int i = datos.length - patron.length; i >= inicio; i--) {
            boolean coincide = true;
            for (int j = 0; j < patron.length; j++) {
                if (datos[i + j] != patron[j]) {
                    coincide = false;
                    break;
                }
            }
            if (coincide) {
                return true;
            }
        }
        return false;
    }
}
