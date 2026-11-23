package pe.gob.dreica.sice.extension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import pe.gob.dreica.sice.soporte.Api;
import pe.gob.dreica.sice.soporte.ClienteApi;
import pe.gob.dreica.sice.soporte.PruebaIntegracion;

/**
 * P-18: el proceso de ejemplo «Constancia de trabajo» (pe.gob.dreica.sice.ejemplo + db/migration/ejemplo)
 * funciona de punta a punta con lo que el núcleo ya ofrece: expediente, checklist, cargo, guardas, efectos,
 * bitácora, notificaciones con la plantilla genérica e indicadores.
 */
@PruebaIntegracion
class ProcesoEjemploIT {

    private static final String PERSONAL = "10000005";

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;

    @Test
    void elProcesoNuevoFuncionaSinTocarElNucleo() throws Exception {
        Api ciudadano = Api.como(mvc, ClienteApi.POSTULANTE);
        Api personal = Api.como(mvc, PERSONAL);

        ciudadano.get("/api/tramites/iniciables")
                .andExpect(jsonPath("$[*].codigo", org.hamcrest.Matchers.hasItem("CONSTANCIA_TRABAJO")));
        String id = Api.json(ciudadano.post("/api/expedientes",
                "{\"tipoTramite\":\"CONSTANCIA_TRABAJO\",\"asunto\":\"Constancia 2020-2025\",\"atributos\":{}}"), "$.id");
        String codigo = Api.json(ciudadano.get("/api/expedientes/{id}", id), "$.codigo");
        assertThat(codigo).matches("DREI-\\d{4}-CT-\\d{6}");

        // Checklist del núcleo: sin el FUT no se puede presentar.
        ciudadano.post("/api/expedientes/{id}/transiciones", "{\"accion\":\"PRESENTAR\",\"comentario\":\"\"}", id)
                .andExpect(status().is4xxClientError());
        ciudadano.archivo("/api/expedientes/{id}/documentos", "archivo", "FUT.pdf", ClienteApi.pdf("FUT-ct"), "FUT", id)
                .andExpect(status().isCreated());
        ciudadano.post("/api/expedientes/{id}/transiciones", "{\"accion\":\"PRESENTAR\",\"comentario\":\"\"}", id)
                .andExpect(status().isOk());
        ciudadano.get("/api/expedientes/{id}/cargos", id).andExpect(jsonPath("$.length()").value(1));

        // Guarda propia del proceso.
        personal.post("/api/expedientes/{id}/transiciones", "{\"accion\":\"EMITIR\",\"comentario\":\"Emitida\"}", id)
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.detail", org.hamcrest.Matchers.containsString("número de la constancia")));
        personal.post("/api/expedientes/{id}/transiciones", "{\"accion\":\"EMITIR\",\"comentario\":\"Constancia N.° 125-2026\"}", id)
                .andExpect(status().isOk());

        // Efecto propio en la bitácora, cuya cadena sigue íntegra.
        long conNumero = jdbc.sql("select count(*) from evento_auditoria where expediente_id = ? and datos like '%125-2026%'")
                .param(UUID.fromString(id)).query(Long.class).single();
        assertThat(conNumero).isEqualTo(1);
        Api.como(mvc, ClienteApi.AUDITOR).post("/api/auditoria/verificacion", null).andExpect(jsonPath("$.integra").value(true));

        // Consulta pública, aviso con la plantilla genérica e indicadores, sin configuración adicional.
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/publico/expedientes/{c}", codigo))
                .andExpect(status().isOk());
        UUID solicitante = jdbc.sql("select id from usuario where dni = ?").param(ClienteApi.POSTULANTE).query(UUID.class).single();
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(jdbc.sql(
                "select count(*) from notificacion where destinatario_id = ? and expediente_id = ? and canal = 'CASILLA'")
                .params(solicitante, UUID.fromString(id)).query(Long.class).single()).isGreaterThanOrEqualTo(2));
        Api.como(mvc, "10000006").get("/api/indicadores/resumen?tipoTramite=CONSTANCIA_TRABAJO&desde=2020-01-01&hasta=" + LocalDate.now())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sistema.conCicloCompleto").value(1))
                .andExpect(jsonPath("$.etapas[0].clave").value("SOLICITUD→EMISION"));
    }
}
