package pe.gob.dreica.sice.documento.infraestructura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pe.gob.dreica.sice.soporte.ServidorS3Falso;

/** El adaptador S3 con el SDK real de AWS contra un S3 falso en memoria (sin Docker ni nube). */
class AlmacenArchivosS3Test {

    private final Clock reloj = Clock.fixed(Instant.parse("2026-10-22T15:00:00Z"), ZoneOffset.UTC);
    private ServidorS3Falso s3;
    private AlmacenArchivosS3 almacen;

    @BeforeEach
    void iniciar() {
        s3 = new ServidorS3Falso("sice-documentos");
        var propiedades = new PropiedadesS3("sice-documentos", "us-east-1", s3.url(), "/documentos/", true, "clave", "secreto");
        almacen = new AlmacenArchivosS3(AlmacenArchivosS3.crearCliente(propiedades), propiedades, reloj);
    }

    @AfterEach
    void detener() {
        almacen.destroy();
        s3.close();
    }

    @Test
    void guardaBajoElPrefijoYLeeLoMismoQueGuardo() {
        byte[] pdf = "%PDF-1.4 contenido de prueba".getBytes(StandardCharsets.US_ASCII);

        String ruta = almacen.guardar(pdf);

        assertThat(ruta).matches("2026/10/[0-9a-f-]{36}\\.pdf");
        assertThat(s3.objetos).containsOnlyKeys("documentos/" + ruta);
        assertThat(s3.tipos.get("documentos/" + ruta)).isEqualTo("application/pdf");
        assertThat(almacen.leer(ruta)).isEqualTo(pdf);
    }

    @Test
    void rechazaRutasQueNoGeneroElSistema() {
        assertThatThrownBy(() -> almacen.leer("../otro-bucket/secreto.pdf")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> almacen.leer("documentos/2026/10/x.pdf")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unArchivoInexistenteDaUnErrorClaro() {
        assertThatThrownBy(() -> almacen.leer("2026/10/00000000-0000-0000-0000-000000000000.pdf"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("S3");
    }

    @Test
    void laVerificacionAlArrancarNoDetieneLaAplicacion() {
        assertThatCode(() -> almacen.verificarAcceso()).doesNotThrowAnyException();
        var otro = new PropiedadesS3("no-existe", "us-east-1", s3.url(), "x", true, "clave", "secreto");
        var malConfigurado = new AlmacenArchivosS3(AlmacenArchivosS3.crearCliente(otro), otro, reloj);
        assertThatCode(malConfigurado::verificarAcceso).doesNotThrowAnyException();
        malConfigurado.destroy();
    }

    @Test
    void exigeElNombreDelBucket() {
        var sinBucket = new PropiedadesS3(" ", null, null, null, false, null, null);
        assertThatThrownBy(() -> new AlmacenArchivosS3(sinBucket, reloj)).hasMessageContaining("SICE_S3_BUCKET");
        assertThat(sinBucket.toString()).doesNotContain("secreto");
    }
}
