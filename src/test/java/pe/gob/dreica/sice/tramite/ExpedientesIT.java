package pe.gob.dreica.sice.tramite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pe.gob.dreica.sice.soporte.ClienteApi;
import pe.gob.dreica.sice.soporte.PruebaIntegracion;

@PruebaIntegracion
class ExpedientesIT {

    @Autowired
    MockMvc mvc;

    private String crear(String token, String atributosJson) throws Exception {
        String cuerpo = mvc.perform(post("/api/expedientes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipoTramite\":\"TRAMITE_GENERAL\",\"asunto\":\"Solicito constancia de trabajo\","
                                + "\"atributos\":" + atributosJson + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(cuerpo, "$.id");
    }

    private ResultActions accion(String token, String id, String accion, String comentario) throws Exception {
        return mvc.perform(post("/api/expedientes/{id}/transiciones", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"accion\":\"" + accion + "\",\"comentario\":\"" + comentario + "\"}"));
    }

    private ResultActions cargar(String token, String id, String requisito, byte[] contenido) throws Exception {
        return mvc.perform(multipart("/api/expedientes/{id}/documentos", id)
                .file(new MockMultipartFile("archivo", requisito.toLowerCase() + ".pdf", "application/pdf", contenido))
                .param("requisito", requisito)
                .header("Authorization", token));
    }

    @Test
    void flujoCompletoDelTramiteGeneral() throws Exception {
        String postulante = ClienteApi.bearer(mvc, ClienteApi.POSTULANTE);
        String mesa = ClienteApi.bearer(mvc, ClienteApi.MESA_PARTES);
        String comite = ClienteApi.bearer(mvc, ClienteApi.COMITE);

        String id = crear(postulante, "{}");
        mvc.perform(get("/api/expedientes/{id}", id).header("Authorization", postulante))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado.codigo").value("EN_PREPARACION"))
                .andExpect(jsonPath("$.checklist[*].codigo", hasItem("FUT")))
                .andExpect(jsonPath("$.checklist[*].codigo", not(hasItem("CONADIS"))))
                .andExpect(jsonPath("$.acciones[?(@.accion=='PRESENTAR')].habilitada").value(false));

        // Sin los documentos obligatorios el motor bloquea la presentación.
        accion(postulante, id, "PRESENTAR", "").andExpect(status().isUnprocessableContent());

        cargar(postulante, id, "FUT", ClienteApi.pdf("fut")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.sha256").isNotEmpty());
        cargar(postulante, id, "DNI", ClienteApi.pdf("dni")).andExpect(status().isCreated());
        // Una segunda carga del mismo requisito crea la versión 2.
        cargar(postulante, id, "DNI", ClienteApi.pdf("dni v2")).andExpect(jsonPath("$.numero").value(2));

        accion(postulante, id, "PRESENTAR", "").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado.codigo").value("PRESENTADO"));
        mvc.perform(get("/api/expedientes/{id}/cargos", id).header("Authorization", postulante))
                .andExpect(jsonPath("$.length()").value(1));

        // Mesa de Partes lo ve en su bandeja, lo admite y lo deriva a la UGEL Ica.
        mvc.perform(get("/api/expedientes").param("vista", "BANDEJA").header("Authorization", mesa))
                .andExpect(jsonPath("$.content[*].id", hasItem(id)));
        accion(mesa, id, "ADMITIR", "").andExpect(jsonPath("$.estado.codigo").value("EN_EVALUACION"));
        String unidades = mvc.perform(get("/api/unidades").header("Authorization", mesa))
                .andReturn().getResponse().getContentAsString();
        List<String> ugelIca = JsonPath.read(unidades, "$[?(@.codigo=='UGEL-ICA')].id");
        String derivado = mvc.perform(post("/api/expedientes/{id}/derivaciones", id).header("Authorization", mesa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"unidadDestinoId\":\"" + ugelIca.getFirst() + "\",\"motivo\":\"Para evaluación\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.derivacionPendiente.unidadDestino").value("UGEL Ica"))
                .andReturn().getResponse().getContentAsString();
        String derivacionId = JsonPath.read(derivado, "$.derivacionPendiente.id");

        mvc.perform(post("/api/expedientes/{id}/derivaciones/{d}/recepcion", id, derivacionId).header("Authorization", comite))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responsableActual.nombre").value("Carla Comité Evaluación"));

        // El comentario es obligatorio para observar.
        accion(comite, id, "OBSERVAR", "").andExpect(status().isUnprocessableContent());
        accion(comite, id, "OBSERVAR", "El FUT no está firmado").andExpect(jsonPath("$.estado.codigo").value("OBSERVADO"));
        // Solo el solicitante subsana.
        accion(comite, id, "SUBSANAR", "").andExpect(status().isUnprocessableContent());
        cargar(postulante, id, "FUT", ClienteApi.pdf("fut firmado")).andExpect(status().isCreated());
        accion(postulante, id, "SUBSANAR", "Adjunto FUT firmado").andExpect(jsonPath("$.estado.codigo").value("EN_EVALUACION"));
        accion(comite, id, "ATENDER", "Se emitió la constancia").andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoFinal").value(true))
                .andExpect(jsonPath("$.acciones.length()").value(0));

        String linea = mvc.perform(get("/api/expedientes/{id}/linea-tiempo", id).header("Authorization", postulante))
                .andReturn().getResponse().getContentAsString();
        List<String> tipos = JsonPath.read(linea, "$[*].tipo");
        assertThat(tipos).contains("MOVIMIENTO", "DERIVACION", "RECEPCION", "DOCUMENTO", "CARGO");
        List<String> hitos = JsonPath.read(linea, "$[?(@.hito != null)].hito");
        assertThat(hitos).containsExactly("RECEPCION", "ATENCION");
    }

    @Test
    void elChecklistDependeDeLosAtributos() throws Exception {
        String postulante = ClienteApi.bearer(mvc, ClienteApi.POSTULANTE);
        String id = crear(postulante, "{\"discapacidad\":true}");
        mvc.perform(get("/api/expedientes/{id}", id).header("Authorization", postulante))
                .andExpect(jsonPath("$.checklist[*].codigo", hasItem("CONADIS")));
    }

    @Test
    void otroPostulanteNoPuedeVerElExpediente() throws Exception {
        String id = crear(ClienteApi.bearer(mvc, ClienteApi.POSTULANTE), "{}");
        mvc.perform(get("/api/expedientes/{id}", id).header("Authorization", ClienteApi.bearer(mvc, ClienteApi.OTRO_POSTULANTE)))
                .andExpect(status().isNotFound());
        cargar(ClienteApi.bearer(mvc, ClienteApi.OTRO_POSTULANTE), id, "FUT", ClienteApi.pdf("intruso"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rechazaArchivosQueNoSonPdf() throws Exception {
        String postulante = ClienteApi.bearer(mvc, ClienteApi.POSTULANTE);
        String id = crear(postulante, "{}");
        cargar(postulante, id, "FUT", "<script>alert(1)</script>".getBytes())
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.type").value("https://sice.dreica.gob.pe/problemas/formato-no-permitido"));
    }

    @Test
    void consultaPublicaSinDatosPersonales() throws Exception {
        String postulante = ClienteApi.bearer(mvc, ClienteApi.POSTULANTE);
        String id = crear(postulante, "{}");
        String detalle = mvc.perform(get("/api/expedientes/{id}", id).header("Authorization", postulante))
                .andReturn().getResponse().getContentAsString();
        String codigo = JsonPath.read(detalle, "$.codigo");

        String publico = mvc.perform(get("/api/publico/expedientes/{codigo}", codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("En trámite"))
                .andExpect(jsonPath("$.ubicacionActual").value("Mesa de Partes - DRE Ica"))
                .andReturn().getResponse().getContentAsString();
        assertThat(publico).doesNotContain(ClienteApi.POSTULANTE).doesNotContain("Rosa").doesNotContain("Quispe");

        mvc.perform(get("/api/publico/expedientes/{codigo}/qr", codigo))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .contentType(MediaType.IMAGE_PNG));
        mvc.perform(get("/api/publico/expedientes/{codigo}", "no-valido")).andExpect(status().isBadRequest());
    }
}
