package pe.gob.dreica.sice.identidad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import pe.gob.dreica.sice.soporte.Api;
import pe.gob.dreica.sice.soporte.ClienteApi;
import pe.gob.dreica.sice.soporte.PruebaIntegracion;

/** P-19: cabeceras de seguridad, configuración pública y barrido de IDOR sobre todos los endpoints de expediente. */
@PruebaIntegracion
class SeguridadIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mapeos;

    @Test
    void lasRespuestasLlevanLasCabecerasDeSeguridad() throws Exception {
        mvc.perform(get("/api/publico/configuracion").secure(true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autenticacion.modo").value("interno"))
                .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("frame-ancestors 'none'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Strict-Transport-Security", org.hamcrest.Matchers.containsString("max-age=31536000")))
                .andExpect(header().string("Permissions-Policy", org.hamcrest.Matchers.containsString("camera=()")))
                .andExpect(header().string("Cross-Origin-Opener-Policy", "same-origin"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }

    @Test
    void losErroresNoRevelanDetallesInternos() throws Exception {
        mvc.perform(get("/api/expedientes/no-es-un-uuid").header("Authorization", ClienteApi.bearer(mvc, ClienteApi.ADMIN)))
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist());
        mvc.perform(get("/api/expedientes")).andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
        mvc.perform(get("/api/expedientes").header("Authorization", "Bearer token.falso.firmado"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void lasMetricasSeExponenParaPrometheus() throws Exception {
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("http_server_requests_seconds")));
        mvc.perform(get("/actuator/env")).andExpect(status().is4xxClientError());
    }

    /**
     * Recorre TODOS los endpoints registrados bajo /api/expedientes/{id}: otro ciudadano no debe obtener
     * nunca una respuesta 2xx sobre un expediente ajeno. Si mañana se agrega un endpoint sin control de acceso,
     * esta prueba falla sin necesidad de actualizarla.
     */
    @Test
    void ningunEndpointDeExpedientePermiteAccederAUnoAjeno() throws Exception {
        Api duenio = Api.como(mvc, ClienteApi.POSTULANTE);
        Api intruso = Api.como(mvc, ClienteApi.OTRO_POSTULANTE);
        String id = Api.json(duenio.post("/api/expedientes",
                "{\"tipoTramite\":\"TRAMITE_GENERAL\",\"asunto\":\"Expediente para prueba IDOR\",\"atributos\":{}}"), "$.id");
        duenio.archivo("/api/expedientes/{id}/documentos", "archivo", "FUT.pdf", ClienteApi.pdf("FUT-idor"), "FUT", id)
                .andExpect(status().isCreated());
        String versionId = jdbc.sql("""
                select v.id from version_documento v join documento d on d.id = v.documento_id where d.expediente_id = ?
                """).param(UUID.fromString(id)).query(String.class).list().getFirst();
        duenio.get("/api/expedientes/{id}", id).andExpect(status().isOk());

        List<String> revisados = new ArrayList<>();
        for (RequestMappingInfo info : mapeos.getHandlerMethods().keySet()) {
            for (String patron : info.getPatternValues()) {
                if (!patron.startsWith("/api/expedientes/{id}")) {
                    continue;
                }
                String url = patron.replace("{id}", id).replace("{versionId}", versionId)
                        .replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
                var metodos = info.getMethodsCondition().getMethods();
                if (metodos.isEmpty() || metodos.contains(RequestMethod.GET)) {
                    int estado = intruso.get(url).andReturn().getResponse().getStatus();
                    assertThat(estado).as("GET " + patron).isIn(403, 404);
                    revisados.add("GET " + patron);
                }
                if (metodos.contains(RequestMethod.POST)) {
                    int estado = intruso.post(url, "{\"accion\":\"PRESENTAR\",\"comentario\":\"x\",\"unidadDestinoId\":\""
                            + UUID.randomUUID() + "\"}").andReturn().getResponse().getStatus();
                    assertThat(estado).as("POST " + patron).isBetween(400, 499);
                    revisados.add("POST " + patron);
                }
            }
        }
        assertThat(revisados).as("endpoints revisados").hasSizeGreaterThanOrEqualTo(8)
                .contains("GET /api/expedientes/{id}/documentos/{versionId}/contenido");
    }

    @Test
    void unUsuarioNoPuedeLeerAvisosDeOtro() throws Exception {
        UUID duenio = jdbc.sql("select id from usuario where dni = ?").param(ClienteApi.POSTULANTE).query(UUID.class).single();
        UUID aviso = UUID.randomUUID();
        jdbc.sql("""
                insert into notificacion (id, destinatario_id, canal, tipo, asunto, cuerpo, creada_en, estado)
                values (?, ?, 'CASILLA', 'PRUEBA', 'Aviso privado', 'Contenido privado', ?, 'ENVIADA')
                """).params(aviso, duenio, java.sql.Timestamp.from(Instant.now())).update();
        Api.como(mvc, ClienteApi.OTRO_POSTULANTE).post("/api/casilla/{id}/lectura", null, aviso).andExpect(status().isNotFound());
        assertThat(jdbc.sql("select leida_en is null from notificacion where id = ?").param(aviso).query(Boolean.class).single()).isTrue();
    }
}
