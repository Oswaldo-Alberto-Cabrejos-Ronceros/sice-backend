package pe.gob.dreica.sice.soporte;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Servidor S3 mínimo en memoria (estilo de ruta: /bucket/clave) para probar el adaptador S3 con el SDK real de AWS,
 * sin Docker ni cuenta en la nube. Implementa lo que usa el sistema: PUT, GET y HEAD de objetos y HEAD del bucket.
 */
public final class ServidorS3Falso implements AutoCloseable {

    public final Map<String, byte[]> objetos = new ConcurrentHashMap<>();
    public final Map<String, String> tipos = new ConcurrentHashMap<>();
    private final String bucket;
    private final HttpServer servidor;

    public ServidorS3Falso(String bucket) {
        this.bucket = bucket;
        try {
            servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        servidor.createContext("/", this::atender);
        servidor.start();
    }

    public String url() {
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    private void atender(HttpExchange x) throws IOException {
        String ruta = x.getRequestURI().getPath().substring(1);
        String bucketPedido = ruta.contains("/") ? ruta.substring(0, ruta.indexOf('/')) : ruta;
        String clave = ruta.contains("/") ? ruta.substring(ruta.indexOf('/') + 1) : "";
        if (!bucket.equals(bucketPedido)) {
            error(x, 404, "NoSuchBucket");
            return;
        }
        switch (x.getRequestMethod()) {
            case "PUT" -> {
                byte[] cuerpo = x.getRequestBody().readAllBytes();
                if (x.getRequestHeaders().getFirst("x-amz-decoded-content-length") != null) {
                    cuerpo = decodificarAwsChunked(cuerpo);
                }
                objetos.put(clave, cuerpo);
                tipos.put(clave, String.valueOf(x.getRequestHeaders().getFirst("Content-Type")));
                x.getResponseHeaders().add("ETag", "\"" + Integer.toHexString(java.util.Arrays.hashCode(cuerpo)) + "\"");
                x.sendResponseHeaders(200, -1);
            }
            case "GET" -> {
                byte[] cuerpo = objetos.get(clave);
                if (cuerpo == null) {
                    error(x, 404, "NoSuchKey");
                    return;
                }
                x.getResponseHeaders().add("Content-Type", tipos.getOrDefault(clave, "application/octet-stream"));
                x.sendResponseHeaders(200, cuerpo.length);
                x.getResponseBody().write(cuerpo);
            }
            case "HEAD" -> x.sendResponseHeaders(clave.isEmpty() || objetos.containsKey(clave) ? 200 : 404, -1);
            default -> error(x, 405, "MethodNotAllowed");
        }
        x.close();
    }

    /**
     * Sobre HTTP sin TLS el SDK firma el cuerpo por trozos ("aws-chunked"): {@code <tamaño hex>;chunk-signature=…\r\n
     * <datos>\r\n} hasta un trozo de tamaño 0. S3 real lo decodifica; aquí se hace lo mismo.
     */
    private static byte[] decodificarAwsChunked(byte[] crudo) {
        var salida = new java.io.ByteArrayOutputStream();
        int i = 0;
        while (i < crudo.length) {
            int finLinea = i;
            while (crudo[finLinea] != '\r') {
                finLinea++;
            }
            String cabecera = new String(crudo, i, finLinea - i, StandardCharsets.US_ASCII);
            int tamano = Integer.parseInt(cabecera.split(";")[0], 16);
            if (tamano == 0) {
                break;
            }
            int inicio = finLinea + 2;
            salida.write(crudo, inicio, tamano);
            i = inicio + tamano + 2;
        }
        return salida.toByteArray();
    }

    private static void error(HttpExchange x, int estado, String codigo) throws IOException {
        byte[] xml = ("<?xml version=\"1.0\" encoding=\"UTF-8\"?><Error><Code>" + codigo + "</Code><Message>" + codigo
                + "</Message></Error>").getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().add("Content-Type", "application/xml");
        if ("HEAD".equals(x.getRequestMethod())) {
            x.sendResponseHeaders(estado, -1);
        } else {
            x.sendResponseHeaders(estado, xml.length);
            x.getResponseBody().write(xml);
        }
        x.close();
    }

    @Override
    public void close() {
        servidor.stop(0);
    }
}
