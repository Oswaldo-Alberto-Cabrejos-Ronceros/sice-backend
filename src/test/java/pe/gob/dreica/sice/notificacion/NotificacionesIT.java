package pe.gob.dreica.sice.notificacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import pe.gob.dreica.sice.notificacion.aplicacion.ServicioRecordatorios;
import pe.gob.dreica.sice.soporte.Api;
import pe.gob.dreica.sice.soporte.ClienteApi;
import pe.gob.dreica.sice.soporte.PruebaIntegracion;

@PruebaIntegracion
class NotificacionesIT {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    ServicioRecordatorios recordatorios;

    private String crearTramite(Api postulante) throws Exception {
        return Api.json(postulante.post("/api/expedientes",
                "{\"tipoTramite\":\"TRAMITE_GENERAL\",\"asunto\":\"Solicito constancia (notificaciones)\",\"atributos\":{}}")
                .andExpect(status().isCreated()), "$.id");
    }

    @Test
    void cadaHitoLlegaALaCasillaYLaLecturaQuedaEnLaBitacora() throws Exception {
        Api postulante = Api.como(mvc, "40000004");
        String id = crearTramite(postulante);
        for (String req : List.of("FUT", "DNI")) {
            postulante.archivo("/api/expedientes/{id}/documentos", "archivo", req + ".pdf", ClienteApi.pdf(req + "-notif"), req, id)
                    .andExpect(status().isCreated());
        }
        postulante.post("/api/expedientes/{id}/transiciones", "{\"accion\":\"PRESENTAR\",\"comentario\":\"\"}", id)
                .andExpect(status().isOk());

        // Asíncrono: el aviso llega tras confirmarse la transacción.
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            String casilla = postulante.get("/api/casilla?soloNoLeidas=true").andReturn().getResponse().getContentAsString();
            List<String> asuntos = JsonPath.read(casilla, "$.content[?(@.expedienteId == '" + id + "')].asunto");
            assertThat(asuntos).anyMatch(a -> a.contains("Presentado")).anyMatch(a -> a.startsWith("Cargo electrónico"));
        });
        // Correo de cortesía registrado (con el adaptador simulado queda ENVIADA).
        long correos = jdbc.sql("select count(*) from notificacion where expediente_id = ?::uuid and canal = 'CORREO' and estado = 'ENVIADA'")
                .param(id).query(Long.class).single();
        assertThat(correos).isGreaterThanOrEqualTo(1);

        String notificacionId = JsonPath.read(postulante.get("/api/casilla").andReturn().getResponse().getContentAsString(), "$.content[0].id");
        Api.como(mvc, "40000005").post("/api/casilla/{id}/lectura", null, notificacionId).andExpect(status().isNotFound());
        postulante.post("/api/casilla/{id}/lectura", null, notificacionId).andExpect(jsonPath("$.leidaEn").isNotEmpty());

        Api auditor = Api.como(mvc, ClienteApi.AUDITOR);
        auditor.get("/api/auditoria/eventos?accion=NOTIFICACION_LEIDA").andExpect(jsonPath("$.content[0].recursoId").value(notificacionId));
        auditor.get("/api/auditoria/eventos?accion=NOTIFICACION_DEPOSITADA").andExpect(jsonPath("$.content[0].datos").isNotEmpty());

        postulante.post("/api/casilla/lectura", null).andExpect(status().isOk());
        postulante.get("/api/casilla/no-leidas").andExpect(jsonPath("$.cantidad").value(0));
    }

    @Test
    void recuerdaUnaSolaVezAntesDelVencimiento() throws Exception {
        Api postulante = Api.como(mvc, "40000006");
        String id = crearTramite(postulante);
        // El estado EN_PREPARACION tiene alerta previa de 1 día: un vencimiento en 2 horas debe generar recordatorio.
        jdbc.sql("update expediente set vence_en = now() + interval '2 hours' where id = ?::uuid").param(id).update();

        recordatorios.procesar();
        recordatorios.procesar();

        long avisos = jdbc.sql("""
                select count(*) from notificacion where expediente_id = ?::uuid and canal = 'CASILLA' and tipo = 'RECORDATORIO'
                """).param(id).query(Long.class).single();
        assertThat(avisos).isEqualTo(1);
        postulante.get("/api/casilla?soloNoLeidas=true").andExpect(jsonPath("$.content[0].asunto").value(org.hamcrest.Matchers.startsWith("Recordatorio")));
    }
}
