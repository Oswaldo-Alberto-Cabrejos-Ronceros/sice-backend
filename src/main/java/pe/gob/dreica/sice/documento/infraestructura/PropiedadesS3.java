package pe.gob.dreica.sice.documento.infraestructura;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Almacenamiento de archivos en un bucket S3 (Amazon S3 o compatible: Cloudflare R2, MinIO, DigitalOcean Spaces).
 * Se activa con {@code sice.archivos.almacen=s3}.
 *
 * @param bucket       nombre del bucket (obligatorio)
 * @param region       región de AWS (p. ej. us-east-1); en R2 se usa {@code auto}
 * @param endpoint     solo para servicios compatibles (R2, MinIO); vacío en Amazon S3
 * @param prefijo      carpeta dentro del bucket donde se guardan los documentos
 * @param rutaCompleta {@code true} = URL con el bucket en la ruta (path-style), lo que pide MinIO
 * @param claveAcceso  Access Key ID; vacío = credenciales del entorno (variables AWS_*, perfil o rol IAM)
 * @param claveSecreta Secret Access Key
 */
@ConfigurationProperties("sice.archivos.s3")
public record PropiedadesS3(String bucket, String region, String endpoint, String prefijo, boolean rutaCompleta,
        String claveAcceso, String claveSecreta) {

    public PropiedadesS3 {
        region = vacio(region) ? "us-east-1" : region;
        prefijo = vacio(prefijo) ? "documentos" : prefijo.replaceAll("^/+|/+$", "");
    }

    static boolean vacio(String valor) {
        return valor == null || valor.isBlank();
    }

    /** Sin la clave secreta (no debe aparecer en logs). */
    @Override
    public String toString() {
        return "PropiedadesS3[bucket=" + bucket + ", region=" + region + ", endpoint=" + endpoint + ", prefijo=" + prefijo + "]";
    }
}
