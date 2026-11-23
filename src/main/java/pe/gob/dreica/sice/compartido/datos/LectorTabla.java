package pe.gob.dreica.sice.compartido.datos;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;

/**
 * Lee una tabla subida por un usuario: Excel (.xlsx) o CSV (coma o punto y coma, con comillas opcionales).
 * La primera fila con datos es la cabecera; las filas vacías se omiten. Cada fila conserva su número real
 * (el que el usuario ve en Excel) para que los mensajes de error lo lleven directo a la celda.
 */
public final class LectorTabla {

    public static final int MAX_FILAS = 2000;
    private static final int MAX_CELDA = 500;

    private LectorTabla() {
    }

    public record Fila(int numero, List<String> celdas) {

        public String celda(int i) {
            return i >= 0 && i < celdas.size() ? celdas.get(i) : "";
        }
    }

    public record Tabla(List<String> cabecera, List<Fila> filas) {
    }

    public static Tabla leer(byte[] archivo) {
        if (archivo == null || archivo.length == 0) {
            throw new ReglaNegocioException("archivo-vacio", "El archivo está vacío.");
        }
        TreeMap<Integer, List<String>> filas;
        if (empiezaCon(archivo, 0x50, 0x4B, 0x03, 0x04)) {
            filas = LectorExcel.leer(archivo, MAX_FILAS + 1);
        } else if (empiezaCon(archivo, 0xD0, 0xCF, 0x11, 0xE0)) {
            throw new ReglaNegocioException("excel-antiguo",
                    "Es un Excel antiguo (.xls). Ábralo y guárdelo como «Libro de Excel (.xlsx)».");
        } else {
            filas = csv(new String(archivo, StandardCharsets.UTF_8));
        }
        if (filas.isEmpty()) {
            throw new ReglaNegocioException("archivo-vacio", "El archivo no tiene datos.");
        }
        Map.Entry<Integer, List<String>> primera = filas.pollFirstEntry();
        List<Fila> datos = new ArrayList<>();
        filas.forEach((n, c) -> datos.add(new Fila(n, c.stream().map(LectorTabla::limpiar).toList())));
        return new Tabla(primera.getValue().stream().map(LectorTabla::limpiar).toList(), datos);
    }

    /** Quita espacios y caracteres de control, y acota el largo: nada de lo que se lea llega crudo a la base. */
    private static String limpiar(String valor) {
        String v = valor == null ? "" : valor.replaceAll("[\\p{Cntrl}\\u200B\\uFEFF]", " ").strip();
        return v.length() > MAX_CELDA ? v.substring(0, MAX_CELDA) : v;
    }

    private static TreeMap<Integer, List<String>> csv(String texto) {
        TreeMap<Integer, List<String>> filas = new TreeMap<>();
        String[] lineas = texto.replace("﻿", "").split("\\r?\\n", -1);
        char separador = 0;
        for (int i = 0; i < lineas.length; i++) {
            if (lineas[i].isBlank()) {
                continue;
            }
            if (filas.size() > MAX_FILAS) {
                throw LectorExcel.demasiadasFilas(MAX_FILAS);
            }
            if (separador == 0) {
                // Excel en español guarda los CSV con punto y coma; se decide por la cabecera.
                separador = lineas[i].chars().filter(c -> c == ';').count()
                        > lineas[i].chars().filter(c -> c == ',').count() ? ';' : ',';
            }
            filas.put(i + 1, partir(lineas[i], separador));
        }
        return filas;
    }

    private static List<String> partir(String linea, char separador) {
        List<String> celdas = new ArrayList<>();
        var actual = new StringBuilder();
        boolean comillas = false;
        for (int i = 0; i < linea.length(); i++) {
            char c = linea.charAt(i);
            if (comillas) {
                if (c == '"' && i + 1 < linea.length() && linea.charAt(i + 1) == '"') {
                    actual.append('"');
                    i++;
                } else if (c == '"') {
                    comillas = false;
                } else {
                    actual.append(c);
                }
            } else if (c == '"') {
                comillas = true;
            } else if (c == separador) {
                celdas.add(actual.toString());
                actual.setLength(0);
            } else {
                actual.append(c);
            }
        }
        celdas.add(actual.toString());
        return celdas;
    }

    private static boolean empiezaCon(byte[] datos, int... firma) {
        if (datos.length < firma.length) {
            return false;
        }
        for (int i = 0; i < firma.length; i++) {
            if ((datos[i] & 0xFF) != firma[i]) {
                return false;
            }
        }
        return true;
    }
}
