package pe.gob.dreica.sice.transparencia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import pe.gob.dreica.sice.soporte.PruebaIntegracion;

@PruebaIntegracion
class DatosAbiertosIT {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcClient jdbc;

    @Test
    void elCatalogoDescribeCadaConjuntoConDiccionarioYLicencia() throws Exception {
        String catalogo = mvc.perform(get("/api/publico/datos-abiertos")).andExpect(status().isOk())
                .andExpect(jsonPath("$.licencia").value(org.hamcrest.Matchers.containsString("CC BY 4.0")))
                .andReturn().getResponse().getContentAsString();
        List<String> ids = JsonPath.read(catalogo, "$.conjuntos[*].id");
        assertThat(ids).contains("expedientes", "bitacora-anclas", "indicadores-gestion", "nombramiento-plazas",
                "nombramiento-resultados-examen", "nombramiento-cuadro-meritos", "nombramiento-adjudicaciones");
        mvc.perform(get("/api/publico/datos-abiertos/expedientes")).andExpect(jsonPath("$.campos[0].nombre").value("codigo"));
        mvc.perform(get("/api/publico/datos-abiertos/no-existe")).andExpect(status().isNotFound());
    }

    @Test
    void lasDescargasNoContienenDatosPersonales() throws Exception {
        for (String id : List.of("expedientes", "nombramiento-resultados-examen", "nombramiento-cuadro-meritos", "nombramiento-adjudicaciones")) {
            String csv = new String(mvc.perform(get("/api/publico/datos-abiertos/{id}/datos.csv", id)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
            assertThat(csv).as(id).startsWith("﻿").doesNotContainPattern("\\b4000\\d{4}\\b").doesNotContain("@sice.test");
        }
        mvc.perform(get("/api/publico/datos-abiertos/nombramiento-plazas/datos.json")).andExpect(status().isOk())
                .andExpect(jsonPath("$.datos[0].codigo_plaza").isNotEmpty());
        mvc.perform(get("/api/publico/datos-abiertos/bitacora-anclas/datos.json"))
                .andExpect(jsonPath("$.datos[0].ultimo_hash").value(org.hamcrest.Matchers.matchesPattern("[0-9a-f]{64}")));
    }

    @Test
    void cuentaLasConsultasCiudadanasSinGuardarDatosDelVisitante() throws Exception {
        long antes = contar("descarga-datos-abiertos");
        mvc.perform(get("/api/publico/datos-abiertos/nombramiento-plazas/datos.csv")).andExpect(status().isOk());
        mvc.perform(get("/api/publico/datos-abiertos/nombramiento-plazas/datos.json")).andExpect(status().isOk());
        assertThat(contar("descarga-datos-abiertos")).isEqualTo(antes + 2);
    }

    private long contar(String recurso) {
        return jdbc.sql("select coalesce(sum(cantidad), 0) from contador_publico where recurso = ?").param(recurso).query(Long.class).single();
    }
}
