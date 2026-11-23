package pe.gob.dreica.sice.indicadores;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import pe.gob.dreica.sice.soporte.Api;
import pe.gob.dreica.sice.soporte.ClienteApi;
import pe.gob.dreica.sice.soporte.PruebaIntegracion;

@PruebaIntegracion
class IndicadoresIT {

    @Autowired
    MockMvc mvc;

    private static final String HOY = LocalDate.now().plusDays(1).toString();

    @Test
    void comparaLineaBaseConElSistemaYExportaLaFicha() throws Exception {
        Api admin = Api.como(mvc, ClienteApi.ADMIN);
        Api director = Api.como(mvc, "10000006");

        // ------------------------------------------------ línea base AS-IS (todo o nada)
        admin.csv("/api/indicadores/linea-base", """
                codigo_referencia,tipo_tramite,fecha_inicio,fecha_cierre,observaciones,dias_subsanacion,fuente,RECEPCION,ATENCION
                X-1,TRAMITE_GENERAL,fecha-mala,,0,,Ficha 1,,
                """).andExpect(jsonPath("$.importados").value(0)).andExpect(jsonPath("$.errores[0]").value(org.hamcrest.Matchers.containsString("Línea 2")));
        admin.csv("/api/indicadores/linea-base", """
                codigo_referencia,tipo_tramite,fecha_inicio,fecha_cierre,observaciones,dias_subsanacion,fuente,RECEPCION,ATENCION
                LB-TG-001,TRAMITE_GENERAL,2025-03-03,2025-03-24,1,5,Archivo DREI caja 12,2025-03-03 09:00,2025-03-24 16:00
                LB-TG-002,TRAMITE_GENERAL,2025-03-05,2025-04-02,0,,Archivo DREI caja 12,2025-03-05 10:30,2025-04-02 11:00
                LB-TG-003,TRAMITE_GENERAL,2025-03-10,2025-03-31,2,8,Archivo DREI caja 13,2025-03-10 08:15,2025-03-31 15:45
                """).andExpect(jsonPath("$.importados").value(3));

        // ------------------------------------------------ un trámite del sistema atendido de punta a punta
        Api postulante = Api.como(mvc, "40000007");
        String id = Api.json(postulante.post("/api/expedientes",
                "{\"tipoTramite\":\"TRAMITE_GENERAL\",\"asunto\":\"Constancia (indicadores)\",\"atributos\":{}}"), "$.id");
        for (String req : List.of("FUT", "DNI")) {
            postulante.archivo("/api/expedientes/{id}/documentos", "archivo", req + ".pdf", ClienteApi.pdf(req + "-kpi"), req, id);
        }
        postulante.post("/api/expedientes/{id}/transiciones", "{\"accion\":\"PRESENTAR\",\"comentario\":\"\"}", id).andExpect(status().isOk());
        Api.como(mvc, ClienteApi.MESA_PARTES).post("/api/expedientes/{id}/transiciones", "{\"accion\":\"ADMITIR\",\"comentario\":\"\"}", id)
                .andExpect(status().isOk());
        Api.como(mvc, ClienteApi.COMITE).post("/api/expedientes/{id}/transiciones", "{\"accion\":\"ATENDER\",\"comentario\":\"Atendido\"}", id)
                .andExpect(status().isOk());

        // ------------------------------------------------ tablero
        director.get("/api/indicadores/resumen?tipoTramite=TRAMITE_GENERAL&desde=2020-01-01&hasta=" + HOY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sistema.conCicloCompleto").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.lineaBase.expedientes").value(3))
                .andExpect(jsonPath("$.lineaBase.pctObservados").value(66.67))
                .andExpect(jsonPath("$.lineaBase.cicloHitosMediaDias").isNumber())
                .andExpect(jsonPath("$.etapas[0].clave").value("RECEPCION→ATENCION"))
                .andExpect(jsonPath("$.etapas[0].variacionPct").isNumber())
                .andExpect(jsonPath("$.pctEtapasEnPlazo").isNumber())
                .andExpect(jsonPath("$.trazabilidad.cadenaIntegra").value(true))
                .andExpect(jsonPath("$.trazabilidad.pctEventosVerificables").value(100.0))
                .andExpect(jsonPath("$.transparencia.conjuntosDatosPublicados").value(7));
        director.get("/api/indicadores/resumen?tipoTramite=NOMBRAMIENTO_DOCENTE&desde=2020-01-01&hasta=" + HOY)
                .andExpect(jsonPath("$.especificos[*].clave", hasItem("pct_alertas_confirmadas")));

        // ------------------------------------------------ ficha (CSV y Excel)
        String csv = new String(director.get("/api/indicadores/ficha?tipoTramite=TRAMITE_GENERAL&desde=2020-01-01&hasta=" + HOY + "&formato=csv")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿origen,codigo,tipo_tramite").contains("hito_RECEPCION").contains("LINEA_BASE,LB-TG-001").contains("SISTEMA,DREI-");
        byte[] xlsx = director.get("/api/indicadores/ficha?tipoTramite=TRAMITE_GENERAL&desde=2020-01-01&hasta=" + HOY + "&formato=xlsx")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(xlsx, 0, 2, StandardCharsets.US_ASCII)).isEqualTo("PK");
        Api.como(mvc, ClienteApi.AUDITOR).get("/api/auditoria/eventos?accion=FICHA_EXPORTADA").andExpect(jsonPath("$.content.length()").value(2));

        // ------------------------------------------------ permisos
        Api.como(mvc, "40000008").get("/api/indicadores/resumen?tipoTramite=TRAMITE_GENERAL&desde=2020-01-01&hasta=" + HOY)
                .andExpect(status().isForbidden());
        director.csv("/api/indicadores/linea-base", "codigo_referencia\n").andExpect(status().isForbidden());
    }
}
