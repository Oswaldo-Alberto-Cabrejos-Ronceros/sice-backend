package pe.gob.dreica.sice.nombramiento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import org.dhatim.fastexcel.Workbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import pe.gob.dreica.sice.compartido.datos.LectorTabla;
import pe.gob.dreica.sice.soporte.Api;
import pe.gob.dreica.sice.soporte.ClienteApi;
import pe.gob.dreica.sice.soporte.PruebaIntegracion;

/** Carga de plazas desde Excel o en pantalla: revisión por campo, corrección y guardado todo o nada. */
@PruebaIntegracion
class CargaPlazasIT {

    @Autowired
    MockMvc mvc;

    private Api comite;
    private String convocatoria;

    @BeforeEach
    void convocatoriaNueva() throws Exception {
        comite = Api.como(mvc, ClienteApi.COMITE);
        convocatoria = Api.json(comite.post("/api/nombramiento/convocatorias", """
                {"codigo":"PLZ-%d","nombre":"Carga de plazas","anio":2026,"parametros":{
                  "notaMinima":60,"pesoExamen":0.7,"pesoExpediente":0.3,"bonifDiscapacidad":15,"bonifFfaa":10,
                  "sedesExamen":["Sede A"],"fechaExamen":"2026-11-29T13:00:00Z","plazoReclamosCantidad":1,
                  "plazoReclamosUnidad":"HORAS","duracionTurnoMin":10,"tiempoConfirmacionSeg":120,"turnosSimultaneos":2,
                  "trasladoMin":0,"trasladoMax":300}}""".formatted(System.nanoTime() % 1_000_000)).andExpect(status().isCreated()), "$.id");
    }

    @Test
    void laPlantillaEsUnExcelQueElSistemaSabeLeer() throws Exception {
        byte[] plantilla = comite.get("/api/nombramiento/convocatorias/{id}/plazas/plantilla", convocatoria)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("plantilla-plazas.xlsx")))
                .andReturn().getResponse().getContentAsByteArray();
        var tabla = LectorTabla.leer(plantilla);
        assertThat(tabla.cabecera()).startsWith("Código de plaza", "Código modular", "Nivel");
        assertThat(tabla.filas()).isEmpty();
    }

    @Test
    void elExcelSeRevisaCampoPorCampoSinGuardarNada() throws Exception {
        byte[] excel = excel(new Object[][] {
                {"Código de plaza", "Código modular", "Nivel", "Modalidad", "Especialidad", "Tipo de plaza", "Lengua (solo EIB)"},
                // Excel guardó el código modular como número (sin el cero inicial): se recupera.
                {"P-01", 300001, "primaria", "", "Educación Primaria", "", ""},
                {"P-02", "0300013", "Primaria", "EBR", "EDUCACION PRIMARIA", "EIB", ""},
                {"P-01", "0399999", "Superior", "EBR", "MATEMATICA", "", ""},
        });
        comite.archivo("/api/nombramiento/convocatorias/{id}/plazas/lectura", "archivo", "plazas.xlsx", excel, null, convocatoria)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conErrores").value(2))
                .andExpect(jsonPath("$.guardadas").value(0))
                .andExpect(jsonPath("$.filas[0].fila").value(2))
                .andExpect(jsonPath("$.filas[0].codigoModular").value("0300001"))
                .andExpect(jsonPath("$.filas[0].institucion").isNotEmpty())
                .andExpect(jsonPath("$.filas[0].nivel").value("PRIMARIA"))
                .andExpect(jsonPath("$.filas[0].modalidad").value("EBR"))
                .andExpect(jsonPath("$.filas[0].especialidad").value("EDUCACION PRIMARIA"))
                .andExpect(jsonPath("$.filas[0].errores").isEmpty())
                .andExpect(jsonPath("$.filas[1].errores.lengua", containsString("lengua originaria")))
                .andExpect(jsonPath("$.filas[2].errores.codigoPlaza", containsString("fila 2")))
                .andExpect(jsonPath("$.filas[2].errores.codigoModular", containsString("0399999")))
                .andExpect(jsonPath("$.filas[2].errores.nivel").exists());
        comite.get("/api/publico/nombramiento/convocatorias/{id}/plazas", convocatoria)
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void conErroresNoSeGuardaNadaYCorregidasSeGuardanTodas() throws Exception {
        String conError = """
                {"filas":[
                  {"codigoPlaza":"Q-01","codigoModular":"0300001","nivel":"PRIMARIA","especialidad":"EDUCACION PRIMARIA","tipos":[]},
                  {"codigoPlaza":"Q-02","codigoModular":"0300013","nivel":"PRIMARIA","especialidad":"EDUCACION PRIMARIA","tipos":["EIB"]}
                ]}""";
        comite.post("/api/nombramiento/convocatorias/{id}/plazas", conError, convocatoria)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.guardadas").value(0))
                .andExpect(jsonPath("$.filas[1].errores.lengua").exists());

        String corregido = conError.replace("\"tipos\":[\"EIB\"]", "\"tipos\":[\"EIB\"],\"lengua\":\"quechua\"");
        comite.post("/api/nombramiento/convocatorias/{id}/plazas/revision", corregido, convocatoria)
                .andExpect(jsonPath("$.conErrores").value(0));
        comite.post("/api/nombramiento/convocatorias/{id}/plazas", corregido, convocatoria)
                .andExpect(jsonPath("$.guardadas").value(2));

        comite.get("/api/publico/nombramiento/convocatorias/{id}/plazas", convocatoria)
                .andExpect(jsonPath("$.length()").value(2));
        // Volver a cargarlas: ya existen.
        comite.post("/api/nombramiento/convocatorias/{id}/plazas/revision", corregido, convocatoria)
                .andExpect(jsonPath("$.filas[0].errores.codigoPlaza", containsString("ya está registrada")));
    }

    @Test
    void buscaInstitucionesYOfreceElCatalogo() throws Exception {
        comite.get("/api/nombramiento/instituciones?texto=03000")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].codigoModular", hasItem("0300001")));
        comite.get("/api/nombramiento/instituciones?texto=%25")
                .andExpect(status().isOk());
        comite.get("/api/nombramiento/convocatorias/{id}/plazas/catalogo", convocatoria)
                .andExpect(jsonPath("$.niveles", hasItem("SECUNDARIA")))
                .andExpect(jsonPath("$.especialidades", hasItem("MATEMATICA")));
    }

    @Test
    void soloElComitePuedeCargarPlazasYLosCamposTienenLimite() throws Exception {
        Api postulante = Api.como(mvc, ClienteApi.POSTULANTE);
        postulante.get("/api/nombramiento/convocatorias/{id}/plazas/plantilla", convocatoria).andExpect(status().isForbidden());
        postulante.post("/api/nombramiento/convocatorias/{id}/plazas", "{\"filas\":[]}", convocatoria)
                .andExpect(status().isForbidden());
        comite.post("/api/nombramiento/convocatorias/{id}/plazas/revision",
                        "{\"filas\":[{\"codigoPlaza\":\"" + "X".repeat(300) + "\"}]}", convocatoria)
                .andExpect(status().isBadRequest());
    }

    private static byte[] excel(Object[][] filas) throws IOException {
        var salida = new ByteArrayOutputStream();
        var libro = new Workbook(salida, "prueba", "1.0");
        var hoja = libro.newWorksheet("Plazas");
        for (int r = 0; r < filas.length; r++) {
            for (int c = 0; c < filas[r].length; c++) {
                Object v = filas[r][c];
                if (v instanceof Number n) {
                    hoja.value(r, c, n);
                } else if (!"".equals(v)) {
                    hoja.value(r, c, (String) v);
                }
            }
        }
        libro.finish();
        return salida.toByteArray();
    }
}
