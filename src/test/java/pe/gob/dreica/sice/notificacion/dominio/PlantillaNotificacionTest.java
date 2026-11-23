package pe.gob.dreica.sice.notificacion.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

class PlantillaNotificacionTest {

    @Test
    void reemplazaVariablesYDejaVaciasLasDesconocidas() {
        String texto = PlantillaNotificacion.reemplazar("Expediente {codigo}: {estado}. {noExiste}",
                Map.of("codigo", "DREI-2026-ND-000001", "estado", "Observado"));
        assertThat(texto).isEqualTo("Expediente DREI-2026-ND-000001: Observado.");
    }

    @Test
    void noInterpretaCaracteresEspecialesDeLosValores() {
        assertThat(PlantillaNotificacion.reemplazar("{comentario}", Map.of("comentario", "Costo $100 \\ total")))
                .isEqualTo("Costo $100 \\ total");
    }
}
