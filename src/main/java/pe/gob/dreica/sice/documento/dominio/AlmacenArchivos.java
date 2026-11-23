package pe.gob.dreica.sice.documento.dominio;

/**
 * Puerto de almacenamiento binario. Adaptadores: sistema de archivos (por defecto) y S3
 * ({@code sice.archivos.almacen=s3}: Amazon S3, Cloudflare R2, MinIO…), sin cambiar el dominio.
 */
public interface AlmacenArchivos {

    /** Guarda el contenido y devuelve la ruta relativa asignada por el almacén. */
    String guardar(byte[] contenido);

    byte[] leer(String ruta);
}
