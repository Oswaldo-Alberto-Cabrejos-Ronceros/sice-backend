package pe.gob.dreica.sice.compartido.pdf;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Map;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

/**
 * Genera PDF desde plantillas Thymeleaf (XHTML) ubicadas en {@code templates/plantillas/}.
 * Thymeleaf escapa los valores, así que los datos del usuario no pueden inyectar marcado.
 */
@Component
public class GeneradorPdf {

    private static final Locale ES_PE = Locale.of("es", "PE");
    private final ITemplateEngine motor;

    public GeneradorPdf(ITemplateEngine motor) {
        this.motor = motor;
    }

    public byte[] generar(String plantilla, Map<String, Object> variables) {
        String html = motor.process("plantillas/" + plantilla, new Context(ES_PE, variables));
        try (var salida = new ByteArrayOutputStream()) {
            new PdfRendererBuilder()
                    .useFastMode()
                    .withHtmlContent(html, null)
                    .toStream(salida)
                    .run();
            return salida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo generar el PDF " + plantilla, e);
        }
    }
}
