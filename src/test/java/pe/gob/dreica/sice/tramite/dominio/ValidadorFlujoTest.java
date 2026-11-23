package pe.gob.dreica.sice.tramite.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import pe.gob.dreica.sice.organizacion.UnidadPlazo;
import pe.gob.dreica.sice.tramite.dominio.DefinicionFlujo.EstadoDef;
import pe.gob.dreica.sice.tramite.dominio.DefinicionFlujo.HitoDef;
import pe.gob.dreica.sice.tramite.dominio.DefinicionFlujo.RequisitoDef;
import pe.gob.dreica.sice.tramite.dominio.DefinicionFlujo.TransicionDef;

class ValidadorFlujoTest {

    private static EstadoDef estado(String codigo, boolean inicial, boolean esFinal) {
        return new EstadoDef(codigo, codigo, inicial, esFinal, true, false, 2, UnidadPlazo.HABILES, 1);
    }

    private static TransicionDef t(String accion, String origen, String destino) {
        return new TransicionDef(accion, accion, origen, destino, "EXPEDIENTE_EVALUAR", false, false, false, false, null);
    }

    private static DefinicionFlujo flujo(List<EstadoDef> estados, List<TransicionDef> transiciones,
            List<RequisitoDef> requisitos) {
        return new DefinicionFlujo("PRUEBA", "Prueba", "PR", null, null, false, estados,
                List.of(new HitoDef("E1", "Hito")), transiciones, requisitos);
    }

    @Test
    void flujoValidoNoTieneErrores() {
        var d = flujo(List.of(estado("A", true, false), estado("B", false, false), estado("C", false, true)),
                List.of(t("IR", "A", "B"), t("TERMINAR", "B", "C"), t("VOLVER", "B", "A")),
                List.of(new RequisitoDef("R1", "R1", null, true, Map.of("atributo", "x", "igual", 1), null)));
        assertThat(ValidadorFlujo.validar(d)).isEmpty();
    }

    @Test
    void detectaVariosInicialesYSinFinal() {
        var d = flujo(List.of(estado("A", true, false), estado("B", true, false)), List.of(t("IR", "A", "B")), null);
        assertThat(ValidadorFlujo.validar(d))
                .anyMatch(e -> e.contains("exactamente un estado inicial"))
                .anyMatch(e -> e.contains("al menos un estado final"));
    }

    @Test
    void detectaEstadosInalcanzablesYCallejonesSinSalida() {
        var d = flujo(List.of(estado("A", true, false), estado("B", false, false), estado("X", false, false),
                        estado("FIN", false, true)),
                List.of(t("IR", "A", "B"), t("CERRAR", "A", "FIN")), null);
        assertThat(ValidadorFlujo.validar(d))
                .anyMatch(e -> e.contains("X no es alcanzable"))
                .anyMatch(e -> e.contains("Desde el estado B no se puede llegar"));
    }

    @Test
    void detectaReferenciasInvalidas() {
        var transiciones = new ArrayList<TransicionDef>(List.of(t("IR", "A", "FIN"), t("SALIR", "FIN", "A")));
        transiciones.add(new TransicionDef("RARO", "x", "A", "NOEXISTE", "", false, false, false, false, "E9"));
        var d = flujo(List.of(estado("A", true, false), estado("FIN", false, true)), transiciones,
                List.of(new RequisitoDef("R1", "R1", null, true, Map.of("atributo", "x", "eval", "1"), null)));
        assertThat(ValidadorFlujo.validar(d))
                .anyMatch(e -> e.contains("no puede salir del estado final"))
                .anyMatch(e -> e.contains("estado inexistente: NOEXISTE"))
                .anyMatch(e -> e.contains("hito inexistente: E9"))
                .anyMatch(e -> e.contains("permiso requerido"))
                .anyMatch(e -> e.contains("Condición inválida en el requisito R1"));
    }
}
