package pe.gob.dreica.sice.documento.infraestructura;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.compartido.config.ConfigReloj;
import pe.gob.dreica.sice.documento.dominio.AlmacenArchivos;

/** Guarda los archivos en un directorio (volumen Docker) con nombres aleatorios por año/mes. */
@Component
@ConditionalOnProperty(name = "sice.archivos.almacen", havingValue = "local", matchIfMissing = true)
class AlmacenArchivosLocal implements AlmacenArchivos {

    private static final DateTimeFormatter CARPETA = DateTimeFormatter.ofPattern("yyyy/MM");

    private final Path raiz;
    private final Clock reloj;

    AlmacenArchivosLocal(@Value("${sice.archivos.directorio}") Path raiz, Clock reloj) {
        this.raiz = raiz.toAbsolutePath().normalize();
        this.reloj = reloj;
    }

    @Override
    public String guardar(byte[] contenido) {
        String relativa = CARPETA.format(reloj.instant().atZone(ConfigReloj.ZONA_LIMA)) + "/" + UUID.randomUUID() + ".pdf";
        Path destino = resolver(relativa);
        try {
            Files.createDirectories(destino.getParent());
            Files.write(destino, contenido, StandardOpenOption.CREATE_NEW);
            return relativa;
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar el archivo", e);
        }
    }

    @Override
    public byte[] leer(String ruta) {
        try {
            return Files.readAllBytes(resolver(ruta));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el archivo", e);
        }
    }

    /** Impide salir del directorio raíz (path traversal) aunque la ruta venga alterada. */
    private Path resolver(String relativa) {
        Path ruta = raiz.resolve(relativa).normalize();
        if (!ruta.startsWith(raiz)) {
            throw new IllegalArgumentException("Ruta fuera del almacén");
        }
        return ruta;
    }
}
