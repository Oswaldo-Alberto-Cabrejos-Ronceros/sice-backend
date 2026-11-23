package pe.gob.dreica.sice.documento.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.soporte.ClienteApi;

class ValidadorPdfTest {

    @Test
    void aceptaUnPdfReal() {
        assertThatCode(() -> ValidadorPdf.validar(ClienteApi.pdf("ok"), 1024)).doesNotThrowAnyException();
    }

    @Test
    void rechazaArchivosQueNoSonPdfAunqueTenganExtension() {
        byte[] html = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> ValidadorPdf.validar(html, 1024))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("Solo se aceptan archivos PDF");
    }

    @Test
    void rechazaPdfTruncadoVacioOGrande() {
        byte[] truncado = "%PDF-1.4\n1 0 obj".getBytes(StandardCharsets.US_ASCII);
        assertThatThrownBy(() -> ValidadorPdf.validar(truncado, 1024)).hasMessageContaining("dañado");
        assertThatThrownBy(() -> ValidadorPdf.validar(new byte[0], 1024)).hasMessageContaining("vacío");
        assertThatThrownBy(() -> ValidadorPdf.validar(ClienteApi.pdf("x"), 10)).hasMessageContaining("tamaño máximo");
    }

    @Test
    void normalizaNombresPeligrosos() {
        assertThat(ValidadorPdf.normalizarNombre("../../etc/passwd")).isEqualTo("passwd.pdf");
        assertThat(ValidadorPdf.normalizarNombre("C:\\docs\\Título Ñandú.PDF")).isEqualTo("Titulo Nandu.PDF");
        assertThat(ValidadorPdf.normalizarNombre(".htaccess")).isEqualTo("documento.htaccess.pdf");
        assertThat(ValidadorPdf.normalizarNombre(null)).isEqualTo("documento.pdf");
    }
}
