package pe.gob.dreica.sice.compartido.datos;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

import pe.gob.dreica.sice.compartido.config.ConfigReloj;

/** CSV RFC 4180 en UTF-8 con BOM (para que Excel respete tildes y ñ). */
public final class Csv {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ConfigReloj.ZONA_LIMA);

    private Csv() {
    }

    public static byte[] escribir(List<String> cabecera, List<List<Object>> filas) {
        var sb = new StringBuilder("﻿");
        sb.append(linea(cabecera.stream().map(Object.class::cast).toList()));
        filas.forEach(f -> sb.append(linea(f)));
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String linea(List<Object> valores) {
        return valores.stream().map(Csv::celda).collect(Collectors.joining(",")) + "\r\n";
    }

    static String celda(Object valor) {
        if (valor == null) {
            return "";
        }
        String texto = valor instanceof Instant i ? FECHA_HORA.format(i) : valor.toString();
        // Evita inyección de fórmulas al abrir el CSV en una hoja de cálculo.
        if (!texto.isEmpty() && "=+-@".indexOf(texto.charAt(0)) >= 0 && !(valor instanceof Number)) {
            texto = "'" + texto;
        }
        if (texto.contains(",") || texto.contains("\"") || texto.contains("\n") || texto.contains("\r")) {
            return "\"" + texto.replace("\"", "\"\"") + "\"";
        }
        return texto;
    }
}
