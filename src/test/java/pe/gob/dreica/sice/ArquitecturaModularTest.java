package pe.gob.dreica.sice;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/** Falla si un módulo usa clases internas de otro o si aparecen ciclos entre módulos. */
class ArquitecturaModularTest {

    private static final ApplicationModules MODULOS = ApplicationModules.of(SiceApplication.class);

    @Test
    void losModulosRespetanSusLimites() {
        MODULOS.verify();
    }

    @Test
    void generaLaDocumentacionDeModulos() {
        new Documenter(MODULOS).writeDocumentation();
    }
}
