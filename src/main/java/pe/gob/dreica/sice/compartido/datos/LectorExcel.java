package pe.gob.dreica.sice.compartido.datos;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;

/**
 * Lector mínimo de la primera hoja de un libro .xlsx (Office Open XML), sin dependencias externas.
 * <p>
 * Seguridad: el archivo viene de un usuario, así que se trata como hostil.
 * <ul>
 *   <li>Bomba zip: se limita el número de entradas y el tamaño descomprimido de cada una y del total.</li>
 *   <li>XXE: el parser XML no admite DTD ni entidades externas.</li>
 *   <li>Fórmulas y macros nunca se ejecutan: se lee el último valor guardado en la celda como texto.</li>
 * </ul>
 */
final class LectorExcel {

    private static final int MAX_ENTRADAS = 500;
    private static final long MAX_ENTRADA = 30L * 1024 * 1024;
    private static final long MAX_TOTAL = 60L * 1024 * 1024;
    private static final int MAX_COLUMNAS = 50;

    private LectorExcel() {
    }

    /** Filas de la primera hoja; la clave es el número de fila de Excel (1, 2, 3...). */
    static TreeMap<Integer, List<String>> leer(byte[] xlsx, int maxFilas) {
        Map<String, byte[]> partes = descomprimir(xlsx);
        try {
            String hoja = rutaPrimeraHoja(partes);
            byte[] contenido = partes.get(hoja);
            if (contenido == null) {
                throw invalido();
            }
            List<String> compartidas = partes.containsKey("xl/sharedStrings.xml")
                    ? textosCompartidos(partes.get("xl/sharedStrings.xml")) : List.of();
            return celdas(contenido, compartidas, maxFilas);
        } catch (XMLStreamException | RuntimeException e) {
            if (e instanceof ReglaNegocioException r) {
                throw r;
            }
            throw invalido();
        }
    }

    /**
     * Se usa {@link ZipFile} (lee el índice central) y no ZipInputStream: muchos generadores de .xlsx dejan los
     * tamaños solo en ese índice. Por eso el archivo pasa por un temporal privado que se borra al terminar.
     */
    private static Map<String, byte[]> descomprimir(byte[] xlsx) {
        Map<String, byte[]> partes = new HashMap<>();
        Path temporal = null;
        try {
            temporal = Files.createTempFile("sice-xlsx-", ".zip");
            Files.write(temporal, xlsx);
            try (var zip = new ZipFile(temporal.toFile())) {
                if (zip.size() > MAX_ENTRADAS) {
                    throw invalido();
                }
                long total = 0;
                for (ZipEntry entrada : Collections.list(zip.entries())) {
                    String nombre = entrada.getName();
                    // Solo interesan las partes XML del libro; el resto (imágenes, macros) ni se descomprime.
                    boolean util = nombre.equals("xl/workbook.xml") || nombre.equals("xl/_rels/workbook.xml.rels")
                            || nombre.equals("xl/sharedStrings.xml") || nombre.startsWith("xl/worksheets/sheet");
                    if (!util || entrada.isDirectory()) {
                        continue;
                    }
                    // El tamaño declarado puede mentir: se cuenta lo que realmente se descomprime.
                    byte[] datos;
                    try (InputStream in = zip.getInputStream(entrada)) {
                        datos = leerAcotado(in, MAX_ENTRADA);
                    }
                    total += datos.length;
                    if (total > MAX_TOTAL) {
                        throw demasiadoGrande();
                    }
                    partes.put(nombre, datos);
                }
            }
        } catch (IOException e) {
            throw invalido();
        } finally {
            if (temporal != null) {
                try {
                    Files.deleteIfExists(temporal);
                } catch (IOException e) {
                    temporal.toFile().deleteOnExit();
                }
            }
        }
        if (!partes.containsKey("xl/workbook.xml")) {
            throw invalido();
        }
        return partes;
    }

    private static byte[] leerAcotado(InputStream entrada, long maximo) throws IOException {
        var salida = new ByteArrayOutputStream();
        byte[] bufer = new byte[8192];
        long leidos = 0;
        int n;
        while ((n = entrada.read(bufer)) > 0) {
            leidos += n;
            if (leidos > maximo) {
                throw demasiadoGrande();
            }
            salida.write(bufer, 0, n);
        }
        return salida.toByteArray();
    }

    /** workbook.xml dice cuál es la primera hoja (por su r:id) y workbook.xml.rels dónde está su archivo. */
    private static String rutaPrimeraHoja(Map<String, byte[]> partes) throws XMLStreamException {
        String rid = null;
        XMLStreamReader x = parser(partes.get("xl/workbook.xml"));
        while (x.hasNext() && rid == null) {
            if (x.next() == XMLStreamConstants.START_ELEMENT && "sheet".equals(x.getLocalName())) {
                rid = atributo(x, "id");
            }
        }
        if (rid != null && partes.containsKey("xl/_rels/workbook.xml.rels")) {
            XMLStreamReader r = parser(partes.get("xl/_rels/workbook.xml.rels"));
            while (r.hasNext()) {
                if (r.next() == XMLStreamConstants.START_ELEMENT && "Relationship".equals(r.getLocalName())
                        && rid.equals(r.getAttributeValue(null, "Id"))) {
                    String destino = r.getAttributeValue(null, "Target");
                    return destino.startsWith("/") ? destino.substring(1) : "xl/" + destino;
                }
            }
        }
        return "xl/worksheets/sheet1.xml";
    }

    private static List<String> textosCompartidos(byte[] xml) throws XMLStreamException {
        List<String> textos = new ArrayList<>();
        XMLStreamReader x = parser(xml);
        StringBuilder actual = null;
        int fonetica = 0;
        while (x.hasNext()) {
            int evento = x.next();
            if (evento == XMLStreamConstants.START_ELEMENT) {
                switch (x.getLocalName()) {
                    case "si" -> actual = new StringBuilder();
                    case "rPh" -> fonetica++;
                    case "t" -> {
                        if (actual != null && fonetica == 0) {
                            actual.append(x.getElementText());
                        }
                    }
                    default -> { }
                }
            } else if (evento == XMLStreamConstants.END_ELEMENT) {
                if ("si".equals(x.getLocalName()) && actual != null) {
                    textos.add(actual.toString());
                    actual = null;
                } else if ("rPh".equals(x.getLocalName())) {
                    fonetica--;
                }
            }
        }
        return textos;
    }

    private static TreeMap<Integer, List<String>> celdas(byte[] xml, List<String> compartidas, int maxFilas)
            throws XMLStreamException {
        TreeMap<Integer, List<String>> filas = new TreeMap<>();
        XMLStreamReader x = parser(xml);
        int fila = 0;
        List<String> actual = null;
        String referencia = null;
        String tipo = null;
        String valor = null;
        while (x.hasNext()) {
            int evento = x.next();
            if (evento == XMLStreamConstants.START_ELEMENT) {
                switch (x.getLocalName()) {
                    case "row" -> {
                        String r = x.getAttributeValue(null, "r");
                        fila = r != null ? Integer.parseInt(r) : fila + 1;
                        actual = new ArrayList<>();
                    }
                    case "c" -> {
                        referencia = x.getAttributeValue(null, "r");
                        tipo = x.getAttributeValue(null, "t");
                        valor = null;
                    }
                    case "v" -> valor = x.getElementText();
                    case "t" -> valor = (valor == null ? "" : valor) + x.getElementText();
                    default -> { }
                }
            } else if (evento == XMLStreamConstants.END_ELEMENT) {
                if ("c".equals(x.getLocalName()) && actual != null) {
                    int columna = referencia != null ? columna(referencia) : actual.size();
                    if (columna < MAX_COLUMNAS) {
                        while (actual.size() <= columna) {
                            actual.add("");
                        }
                        actual.set(columna, texto(tipo, valor, compartidas));
                    }
                } else if ("row".equals(x.getLocalName()) && actual != null) {
                    if (actual.stream().anyMatch(v -> !v.isBlank())) {
                        if (filas.size() >= maxFilas) {
                            throw demasiadasFilas(maxFilas);
                        }
                        filas.put(fila, actual);
                    }
                    actual = null;
                }
            }
        }
        return filas;
    }

    private static String texto(String tipo, String valor, List<String> compartidas) {
        if (valor == null) {
            return "";
        }
        if ("s".equals(tipo)) {
            int i = Integer.parseInt(valor.trim());
            return i >= 0 && i < compartidas.size() ? compartidas.get(i) : "";
        }
        if ("b".equals(tipo)) {
            return "1".equals(valor) ? "VERDADERO" : "FALSO";
        }
        if (tipo == null || "n".equals(tipo)) {
            // Números: 2701001.0 → "2701001"; 3.00001E5 → "300001".
            try {
                return new BigDecimal(valor.trim()).stripTrailingZeros().toPlainString();
            } catch (NumberFormatException e) {
                return valor;
            }
        }
        return valor;
    }

    /** "C12" → 2 (base 0). */
    private static int columna(String referencia) {
        int c = 0;
        for (int i = 0; i < referencia.length() && Character.isLetter(referencia.charAt(i)); i++) {
            c = c * 26 + (Character.toUpperCase(referencia.charAt(i)) - 'A' + 1);
        }
        return c - 1;
    }

    private static String atributo(XMLStreamReader x, String local) {
        for (int i = 0; i < x.getAttributeCount(); i++) {
            if (local.equals(x.getAttributeLocalName(i))) {
                return x.getAttributeValue(i);
            }
        }
        return null;
    }

    private static XMLStreamReader parser(byte[] xml) throws XMLStreamException {
        XMLInputFactory f = XMLInputFactory.newFactory();
        f.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        f.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        f.setProperty(XMLInputFactory.IS_REPLACING_ENTITY_REFERENCES, false);
        return f.createXMLStreamReader(new ByteArrayInputStream(xml));
    }

    static ReglaNegocioException demasiadasFilas(int maximo) {
        return new ReglaNegocioException("demasiadas-filas",
                "El archivo tiene más de " + maximo + " filas con datos. Divídalo en partes más pequeñas.");
    }

    private static ReglaNegocioException demasiadoGrande() {
        return new ReglaNegocioException("archivo-muy-grande",
                "El Excel es demasiado grande. Deje solo la hoja con los datos y vuelva a intentarlo.");
    }

    private static ReglaNegocioException invalido() {
        return new ReglaNegocioException("excel-invalido",
                "No se pudo leer el Excel. Ábralo y guárdelo de nuevo como «Libro de Excel (.xlsx)».");
    }
}
