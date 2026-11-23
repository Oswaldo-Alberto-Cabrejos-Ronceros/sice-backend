package pe.gob.dreica.sice.extension;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

/**
 * P-18: verifica que agregar el proceso de ejemplo no exigió cambiar el núcleo.
 * 1) Ningún archivo de src/main lo menciona (ni Java, ni SQL, ni configuración).
 * 2) El proceso solo depende de la SPI pública del motor y del módulo compartido.
 */
class NucleoIntactoTest {

    @Test
    void ningunArchivoDelNucleoMencionaAlProcesoDeEjemplo() throws IOException {
        List<Path> conReferencias;
        try (Stream<Path> archivos = Files.walk(Path.of("src", "main"))) {
            conReferencias = archivos.filter(Files::isRegularFile)
                    .filter(p -> p.toString().matches(".*\\.(java|sql|yml|yaml|properties|html)$"))
                    .filter(p -> {
                        try {
                            String t = Files.readString(p);
                            return t.contains("CONSTANCIA_TRABAJO") || t.contains("sice.ejemplo");
                        } catch (IOException e) {
                            throw new java.io.UncheckedIOException(e);
                        }
                    })
                    .toList();
        }
        assertThat(conReferencias).isEmpty();
    }

    @Test
    void elProcesoSoloUsaLaSpiDelMotor() {
        var clases = new ClassFileImporter().importPackages("pe.gob.dreica.sice.ejemplo");
        assertThat(clases).isNotEmpty();
        classes().that().resideInAPackage("pe.gob.dreica.sice.ejemplo..")
                .should().onlyDependOnClassesThat().resideInAnyPackage(
                        "pe.gob.dreica.sice.ejemplo..", "pe.gob.dreica.sice.tramite.spi..", "pe.gob.dreica.sice.compartido..",
                        "java..", "org.springframework..")
                .check(clases);
    }
}
