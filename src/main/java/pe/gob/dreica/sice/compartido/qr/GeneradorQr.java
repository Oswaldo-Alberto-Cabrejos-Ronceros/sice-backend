package pe.gob.dreica.sice.compartido.qr;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Base64;
import java.util.Map;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

public final class GeneradorQr {

    private GeneradorQr() {
    }

    public static byte[] png(String contenido, int tamano) {
        try (var salida = new ByteArrayOutputStream()) {
            var matriz = new QRCodeWriter().encode(contenido, BarcodeFormat.QR_CODE, tamano, tamano,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 1));
            MatrixToImageWriter.writeToStream(matriz, "PNG", salida);
            return salida.toByteArray();
        } catch (WriterException e) {
            throw new IllegalArgumentException("Contenido no codificable en QR", e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Para incrustar el QR en plantillas HTML/PDF. */
    public static String dataUri(String contenido, int tamano) {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(png(contenido, tamano));
    }
}
