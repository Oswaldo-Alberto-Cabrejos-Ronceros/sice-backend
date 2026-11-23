package pe.gob.dreica.sice.documento.infraestructura;

import java.net.URI;
import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.compartido.config.ConfigReloj;
import pe.gob.dreica.sice.documento.dominio.AlmacenArchivos;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

/**
 * Guarda los documentos en un bucket S3. La ruta que se registra en la base de datos es la misma que con el
 * almacén local ({@code 2026/10/<uuid>.pdf}); en el bucket va bajo el prefijo configurado. Así, para migrar los
 * archivos existentes basta con copiar la carpeta local al bucket ({@code aws s3 sync}).
 * <p>
 * El bucket debe ser PRIVADO: los documentos solo se entregan a través de la API, que verifica permisos.
 */
@Component
@ConditionalOnProperty(name = "sice.archivos.almacen", havingValue = "s3")
class AlmacenArchivosS3 implements AlmacenArchivos, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(AlmacenArchivosS3.class);
    private static final DateTimeFormatter CARPETA = DateTimeFormatter.ofPattern("yyyy/MM");
    /** Rutas que genera este sistema; cualquier otra se rechaza (evita leer objetos ajenos del bucket). */
    private static final Pattern RUTA_VALIDA = Pattern.compile("[0-9]{4}/[0-9]{2}/[0-9a-f-]{36}\\.pdf");

    private final S3Client s3;
    private final PropiedadesS3 propiedades;
    private final Clock reloj;

    @Autowired
    AlmacenArchivosS3(PropiedadesS3 propiedades, Clock reloj) {
        this(crearCliente(propiedades), propiedades, reloj);
    }

    /** Para pruebas: con un cliente ya construido. */
    AlmacenArchivosS3(S3Client s3, PropiedadesS3 propiedades, Clock reloj) {
        if (PropiedadesS3.vacio(propiedades.bucket())) {
            throw new IllegalStateException("Con sice.archivos.almacen=s3 debe definir sice.archivos.s3.bucket (SICE_S3_BUCKET)");
        }
        this.s3 = s3;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    static S3Client crearCliente(PropiedadesS3 p) {
        var constructor = S3Client.builder()
                .region(Region.of(p.region()))
                .httpClient(UrlConnectionHttpClient.create())
                .credentialsProvider(credenciales(p))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(p.rutaCompleta()).build());
        if (!PropiedadesS3.vacio(p.endpoint())) {
            // Los servicios compatibles (R2, MinIO) no siempre aceptan las sumas de verificación que el SDK agrega
            // por defecto desde la versión 2.30: solo se envían cuando la operación las exige.
            constructor.endpointOverride(URI.create(p.endpoint()))
                    .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                    .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED);
        }
        return constructor.build();
    }

    private static AwsCredentialsProvider credenciales(PropiedadesS3 p) {
        if (!PropiedadesS3.vacio(p.claveAcceso())) {
            return StaticCredentialsProvider.create(AwsBasicCredentials.create(p.claveAcceso(), p.claveSecreta()));
        }
        return DefaultCredentialsProvider.builder().build();
    }

    @Override
    public String guardar(byte[] contenido) {
        String ruta = CARPETA.format(reloj.instant().atZone(ConfigReloj.ZONA_LIMA)) + "/" + UUID.randomUUID() + ".pdf";
        try {
            s3.putObject(b -> b.bucket(propiedades.bucket()).key(clave(ruta)).contentType("application/pdf")
                    .contentLength((long) contenido.length), RequestBody.fromBytes(contenido));
            return ruta;
        } catch (SdkException e) {
            throw new IllegalStateException("No se pudo guardar el archivo en el almacén S3", e);
        }
    }

    @Override
    public byte[] leer(String ruta) {
        if (ruta == null || !RUTA_VALIDA.matcher(ruta).matches()) {
            throw new IllegalArgumentException("Ruta fuera del almacén");
        }
        try {
            return s3.getObjectAsBytes(b -> b.bucket(propiedades.bucket()).key(clave(ruta))).asByteArray();
        } catch (SdkException e) {
            throw new IllegalStateException("No se pudo leer el archivo del almacén S3", e);
        }
    }

    String clave(String ruta) {
        return propiedades.prefijo() + "/" + ruta;
    }

    /** Al arrancar comprueba el acceso al bucket y deja un mensaje claro si falla (no impide arrancar). */
    @EventListener(ApplicationReadyEvent.class)
    void verificarAcceso() {
        try {
            s3.headBucket(b -> b.bucket(propiedades.bucket()));
            log.info("Almacén de archivos: S3, bucket '{}' accesible", propiedades.bucket());
        } catch (SdkException e) {
            log.error("Almacén de archivos S3: no se pudo acceder al bucket '{}' ({}). Revise SICE_S3_BUCKET, "
                    + "SICE_S3_REGION, SICE_S3_ENDPOINT y las credenciales.", propiedades.bucket(), e.getMessage());
        }
    }

    @Override
    public void destroy() {
        s3.close();
    }
}
