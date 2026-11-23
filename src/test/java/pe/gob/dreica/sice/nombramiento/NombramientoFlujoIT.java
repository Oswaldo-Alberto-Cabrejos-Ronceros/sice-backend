package pe.gob.dreica.sice.nombramiento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioAdjudicacion;
import pe.gob.dreica.sice.soporte.Api;
import pe.gob.dreica.sice.soporte.ClienteApi;
import pe.gob.dreica.sice.soporte.PruebaIntegracion;

/**
 * Concurso completo de punta a punta (E1 a E6) con los servicios PIDE simulados, tal como lo describe el TO-BE.
 * Postulantes: 40000011..40000014 (normales) y 40000015 (SUNEDU no registra su título).
 */
@PruebaIntegracion
class NombramientoFlujoIT {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    ServicioAdjudicacion adjudicacion;

    private static final List<String> POSTULANTES = List.of("40000011", "40000012", "40000013", "40000014", "40000015");

    @Test
    void concursoCompletoDeE1aE6() throws Exception {
        Api comite = Api.como(mvc, ClienteApi.COMITE);
        Api personal = Api.como(mvc, "10000005");
        Api director = Api.como(mvc, "10000006");
        Api auditor = Api.como(mvc, ClienteApi.AUDITOR);
        String ugelIca = jdbc.sql("select id::text from unidad_organica where codigo = 'UGEL-ICA'").query(String.class).single();

        // ---------------------------------------------------------- N-01 convocatoria y plazas
        String codigoConv = "NOM-IT-" + (System.nanoTime() % 100000);
        String convocatoriaId = Api.json(comite.post("/api/nombramiento/convocatorias", """
                {"codigo":"%s","nombre":"Concurso de prueba","anio":2026,"parametros":{
                  "notaMinima":60,"pesoExamen":0.7,"pesoExpediente":0.3,"bonifDiscapacidad":15,"bonifFfaa":10,
                  "sedesExamen":["Sede A","Sede B"],"fechaExamen":"2026-11-29T13:00:00Z","plazoReclamosCantidad":1,
                  "plazoReclamosUnidad":"HORAS","duracionTurnoMin":10,"tiempoConfirmacionSeg":120,"turnosSimultaneos":2,
                  "trasladoMin":0,"trasladoMax":300}}""".formatted(codigoConv)).andExpect(status().isCreated()), "$.id");
        comite.csv("/api/nombramiento/convocatorias/{id}/plazas/importacion", """
                codigo_plaza,codigo_modular,nivel,modalidad,especialidad,tipos,lengua
                T001,0300001,PRIMARIA,EBR,EDUCACION PRIMARIA,,
                T002,0300002,PRIMARIA,EBR,EDUCACION PRIMARIA,,
                T003,0300003,PRIMARIA,EBR,EDUCACION PRIMARIA,,
                T004,0300013,PRIMARIA,EBR,EDUCACION PRIMARIA,EIB,QUECHUA
                """, convocatoriaId).andExpect(jsonPath("$.importadas").value(4));

        // ---------------------------------------------------------- N-02/N-03 inscripción (E1)
        Map<String, Api> docentes = new LinkedHashMap<>();
        Map<String, String> postulaciones = new LinkedHashMap<>();
        for (String dni : POSTULANTES) {
            Api d = Api.como(mvc, dni);
            docentes.put(dni, d);
            d.get("/api/nombramiento/inscripcion/prellenado").andExpect(status().isOk()).andExpect(jsonPath("$.dni").value(dni));
            String version = Api.json(d.get("/api/publico/consentimientos/TRATAMIENTO_DATOS_TRAMITES"), "$.version");
            String celular = "9" + dni;
            String inscripcion = """
                    {"celular":"%s","correo":"d%s@prueba.pe","institucionFormacion":"IESPP Ica","anioEgreso":2015,
                     "especialidad":"EDUCACION PRIMARIA","nivel":"PRIMARIA","modalidad":"EBR","ugelId":"%s",
                     "tiposPlaza":[],"discapacidad":%s,"licenciadoFfaa":false,"codigoFirma":"%s"}""";
            // Sin consentimiento no puede inscribirse.
            d.post("/api/nombramiento/convocatorias/{id}/postulaciones", inscripcion.formatted(celular, dni, ugelIca,
                    false, d.codigoFirma("DJ_INSCRIPCION", celular)), convocatoriaId)
                    .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.detail", containsString("datos personales")));
            d.post("/api/consentimientos", "{\"finalidad\":\"TRATAMIENTO_DATOS_TRAMITES\",\"version\":\"" + version + "\"}")
                    .andExpect(status().isCreated());
            var r = d.post("/api/nombramiento/convocatorias/{id}/postulaciones", inscripcion.formatted(celular, dni, ugelIca,
                    dni.equals("40000012"), d.codigoFirma("DJ_INSCRIPCION", celular)), convocatoriaId)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.estado").value("INSCRITO"))
                    .andExpect(jsonPath("$.constanciaVersionId").isNotEmpty())
                    .andExpect(jsonPath("$.datos.nombres").isNotEmpty());
            postulaciones.put(dni, Api.json(r, "$.id"));
        }
        // Duplicidad
        docentes.get("40000011").post("/api/nombramiento/convocatorias/{id}/postulaciones", "{}", convocatoriaId)
                .andExpect(status().isBadRequest());

        // ---------------------------------------------------------- N-04 examen (E2)
        comite.post("/api/nombramiento/convocatorias/{id}/fase", "{\"fase\":\"EXAMEN\"}", convocatoriaId).andExpect(status().isOk());
        String codigoExp = Api.json(docentes.get("40000011").get("/api/nombramiento/postulaciones/{id}", postulaciones.get("40000011")), "$.codigoExpediente");
        comite.post("/api/nombramiento/examen/{codigo}/asistencia", null, codigoExp).andExpect(jsonPath("$.asistio").value(true));
        String resultados = """
                dni,puntaje
                40000011,82
                40000012,75.5
                40000013,70
                40000014,45
                40000015,90
                """;
        comite.csv("/api/nombramiento/convocatorias/{id}/resultados?confirmar=false", resultados + "99999999,50\n", convocatoriaId)
                .andExpect(jsonPath("$.errores").value(1)).andExpect(jsonPath("$.guardado").value(false));
        comite.csv("/api/nombramiento/convocatorias/{id}/resultados?confirmar=true", resultados, convocatoriaId)
                .andExpect(jsonPath("$.guardado").value(true));
        comite.post("/api/nombramiento/convocatorias/{id}/resultados/publicacion", null, convocatoriaId)
                .andExpect(jsonPath("$.aprobados").value(4));
        estado(docentes.get("40000014"), postulaciones.get("40000014"), "NO_APROBO");

        // ---------------------------------------------------------- N-05 expediente digital y presentación (E3)
        List<String> aprobados = List.of("40000011", "40000012", "40000013", "40000015");
        for (String dni : aprobados) {
            Api d = docentes.get(dni);
            String pid = postulaciones.get(dni);
            String expId = Api.json(d.get("/api/nombramiento/postulaciones/{id}", pid), "$.expedienteId");
            // El FUT no se carga como archivo: se genera y firma en línea.
            d.archivo("/api/expedientes/{id}/documentos", "archivo", "fut.pdf", ClienteApi.pdf("fut"), "FUT", expId)
                    .andExpect(status().isUnprocessableContent());
            d.post("/api/nombramiento/postulaciones/{id}/documentos-firmados",
                    "{\"codigo\":\"" + d.codigoFirma("FIRMA_FUT_DJ", null) + "\"}", pid).andExpect(status().isOk());
            List<String> requisitos = new ArrayList<>(List.of("DNI", "TITULO", "CERTIFICADO_ESTUDIOS", "CERTIFICADO_SALUD", "ANTECEDENTES_PENALES"));
            if (dni.equals("40000012")) {
                requisitos.add("CONADIS"); // checklist dinámico: declaró discapacidad
            }
            for (String req : requisitos) {
                d.archivo("/api/expedientes/{id}/documentos", "archivo", req + ".pdf", ClienteApi.pdf(dni + req), req, expId)
                        .andExpect(status().isCreated());
            }
            d.post("/api/expedientes/{id}/transiciones", "{\"accion\":\"PRESENTAR_EXPEDIENTE\",\"comentario\":\"\"}", expId)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.estado.codigo").value("EN_VERIFICACION"));
        }

        // ---------------------------------------------------------- N-06/N-07 verificación PIDE asíncrona y alertas
        for (String dni : aprobados) {
            esperarVerificacion(comite, postulaciones.get(dni));
        }
        comite.get("/api/nombramiento/postulaciones/{id}/verificacion", postulaciones.get("40000015"))
                .andExpect(jsonPath("$.documentos[?(@.requisito=='TITULO')].semaforo").value("ROJO"))
                .andExpect(jsonPath("$.alertas[*].tipo", hasItem("TITULO_NO_REGISTRADO")));
        comite.get("/api/nombramiento/convocatorias/{id}/verificacion?soloExcepciones=true", convocatoriaId)
                .andExpect(jsonPath("$[0].codigo").isNotEmpty());

        // ---------------------------------------------------------- N-08/N-09 observación y subsanación
        String p13 = postulaciones.get("40000013");
        comite.post("/api/nombramiento/postulaciones/{id}/observaciones",
                "{\"requisito\":\"CERTIFICADO_SALUD\",\"descripcion\":\"El certificado es ilegible.\"}", p13).andExpect(status().isCreated());
        comite.post("/api/nombramiento/postulaciones/{id}/observacion", "{\"comentario\":\"Subsanar en 2 días hábiles\"}", p13)
                .andExpect(status().isOk());
        Api d13 = docentes.get("40000013");
        String exp13 = Api.json(d13.get("/api/nombramiento/postulaciones/{id}", p13), "$.expedienteId");
        d13.get("/api/nombramiento/postulaciones/{id}", p13).andExpect(jsonPath("$.estado").value("OBSERVADO"))
                .andExpect(jsonPath("$.observaciones[0].plazoHasta").isNotEmpty());
        d13.archivo("/api/expedientes/{id}/documentos", "archivo", "dni2.pdf", ClienteApi.pdf("dni otra vez"), "DNI", exp13)
                .andExpect(status().isUnprocessableContent());
        d13.post("/api/expedientes/{id}/transiciones", "{\"accion\":\"SUBSANAR\",\"comentario\":\"\"}", exp13)
                .andExpect(status().isUnprocessableContent());
        d13.archivo("/api/expedientes/{id}/documentos", "archivo", "salud2.pdf", ClienteApi.pdf("salud legible"), "CERTIFICADO_SALUD", exp13)
                .andExpect(status().isCreated());
        d13.post("/api/expedientes/{id}/transiciones", "{\"accion\":\"SUBSANAR\",\"comentario\":\"\"}", exp13)
                .andExpect(jsonPath("$.estado.codigo").value("EN_VERIFICACION"));
        esperarVerificacion(comite, p13);

        // ---------------------------------------------------------- decisión humana (E4)
        for (String dni : aprobados) {
            String pid = postulaciones.get(dni);
            String vista = comite.get("/api/nombramiento/postulaciones/{id}/verificacion", pid).andReturn().getResponse().getContentAsString();
            List<String> pendientes = JsonPath.read(vista, "$.alertas[?(@.estado=='PENDIENTE')].id");
            if (dni.equals("40000015")) {
                comite.post("/api/nombramiento/postulaciones/{id}/conformidad", "{\"puntajeExpediente\":70,\"motivo\":\"x\"}", pid)
                        .andExpect(status().isUnprocessableContent()); // alertas sin revisar
                for (String a : pendientes) {
                    comite.post("/api/nombramiento/alertas/{id}/decision", "{\"confirmar\":true,\"motivo\":\"Título no registrado en SUNEDU\"}", a)
                            .andExpect(status().isOk());
                }
                comite.post("/api/nombramiento/postulaciones/{id}/no-apto", "{\"motivo\":\"No acredita título profesional\"}", pid)
                        .andExpect(status().isOk());
                continue;
            }
            for (String a : pendientes) {
                comite.post("/api/nombramiento/alertas/{id}/decision", "{\"confirmar\":false,\"motivo\":\"Revisado el PDF: es correcto\"}", a);
            }
            String puntaje = Map.of("40000011", "60", "40000012", "70", "40000013", "80").get(dni);
            comite.post("/api/nombramiento/postulaciones/{id}/conformidad",
                    "{\"puntajeExpediente\":" + puntaje + ",\"motivo\":\"Cumple los requisitos\"}", pid).andExpect(status().isOk());
        }

        // ---------------------------------------------------------- N-10/N-11 méritos y reclamos
        comite.post("/api/nombramiento/convocatorias/{id}/cuadros/preliminar", null, convocatoriaId)
                .andExpect(jsonPath("$.sha256").isNotEmpty());
        // 40000012: (75.5×0.7 + 70×0.3) × 1.15 = 84.928 → 1.º · 40000011: 75.4 → 2.º · 40000013: 73 → 3.º
        comite.get("/api/nombramiento/convocatorias/{id}/cuadros/PRELIMINAR", convocatoriaId)
                .andExpect(jsonPath("$[0].dni").value("40000012"));
        docentes.get("40000011").post("/api/nombramiento/postulaciones/{id}/reclamos",
                "{\"fundamento\":\"Mi experiencia docente no fue considerada en la evaluación del expediente.\"}",
                postulaciones.get("40000011")).andExpect(status().isCreated());
        comite.post("/api/nombramiento/convocatorias/{id}/cuadros/definitivo", null, convocatoriaId)
                .andExpect(status().isConflict()); // plazo de reclamos abierto
        String reclamoId = Api.json(comite.get("/api/nombramiento/convocatorias/{id}/reclamos", convocatoriaId), "$[0].id");
        comite.post("/api/nombramiento/reclamos/{id}/resolucion",
                "{\"fundado\":true,\"respuesta\":\"Se acredita experiencia adicional\",\"puntajeExpedienteCorregido\":90}", reclamoId)
                .andExpect(status().isOk());
        // Simula el vencimiento del plazo de reclamos (1 hora).
        jdbc.sql("update convocatoria set reclamos_hasta = now() - interval '1 minute' where id = ?::uuid").param(convocatoriaId).update();
        comite.post("/api/nombramiento/convocatorias/{id}/cuadros/definitivo", null, convocatoriaId).andExpect(status().isOk());
        var definitivo = comite.get("/api/nombramiento/convocatorias/{id}/cuadros/DEFINITIVO", convocatoriaId)
                .andReturn().getResponse().getContentAsString();
        List<String> orden = JsonPath.read(definitivo, "$[*].dni");
        assertThat(orden).containsExactly("40000012", "40000011", "40000013"); // 40000011 sube con el reclamo (84.4)

        // ---------------------------------------------------------- N-12..N-16 adjudicación (E5)
        comite.post("/api/nombramiento/convocatorias/{id}/adjudicacion/inicio", null, convocatoriaId).andExpect(status().isOk());
        comite.get("/api/nombramiento/convocatorias/{id}/adjudicacion", convocatoriaId)
                .andExpect(jsonPath("$.turnos[0].estado").value("EN_CURSO"))
                .andExpect(jsonPath("$.turnos[1].estado").value("EN_CURSO"))
                .andExpect(jsonPath("$.turnos[2].estado").value("PROGRAMADO"));

        Api primero = docentes.get("40000012");
        String p12 = postulaciones.get("40000012");
        List<String> elegibles = JsonPath.read(primero.get("/api/nombramiento/postulaciones/{id}/plazas-elegibles", p12)
                .andReturn().getResponse().getContentAsString(), "$[*].codigoPlaza");
        assertThat(elegibles).containsExactlyInAnyOrder("T001", "T002", "T003"); // T004 es EIB
        String plazaT001 = jdbc.sql("select id::text from plaza where codigo_plaza = 'T001' and convocatoria_id = ?::uuid")
                .param(convocatoriaId).query(String.class).single();
        String reserva = Api.json(primero.post("/api/nombramiento/postulaciones/{id}/reservas", "{\"plazaId\":\"" + plazaT001 + "\"}", p12)
                .andExpect(status().isCreated()), "$.reservaId");

        Api segundo = docentes.get("40000011");
        String p11 = postulaciones.get("40000011");
        segundo.post("/api/nombramiento/postulaciones/{id}/reservas", "{\"plazaId\":\"" + plazaT001 + "\"}", p11)
                .andExpect(status().isConflict()); // tomada por otro docente

        String adjudicacionId = Api.json(primero.post("/api/nombramiento/reservas/{id}/confirmacion", null, reserva), "$.adjudicacionId");
        primero.post("/api/nombramiento/adjudicaciones/{id}/acta/firma",
                "{\"codigo\":\"" + primero.codigoFirma("FIRMA_ACTA_ADJUDICACION", null) + "\"}", adjudicacionId).andExpect(status().isOk());
        estado(primero, p12, "ADJUDICADO");

        // El segundo libera su turno sin plaza; empieza el tercero.
        segundo.post("/api/nombramiento/postulaciones/{id}/sin-plaza", null, p11).andExpect(status().isOk());
        estado(segundo, p11, "SIN_PLAZA");
        comite.get("/api/nombramiento/convocatorias/{id}/adjudicacion", convocatoriaId)
                .andExpect(jsonPath("$.turnos[2].estado").value("EN_CURSO"));

        // ---------------------------------------------------------- N-17/N-18 resolución y toma de posesión (E6)
        personal.post("/api/nombramiento/adjudicaciones/{id}/resolucion", null, adjudicacionId).andExpect(status().isOk());
        String resolucionId = Api.json(personal.get("/api/nombramiento/convocatorias/{id}/resoluciones", convocatoriaId), "$[0].resolucionId");
        personal.post("/api/nombramiento/resoluciones/{id}/envio", null, resolucionId).andExpect(status().isOk());
        director.post("/api/nombramiento/resoluciones/{id}/devolucion", "{\"motivo\":\"Corregir el cargo\"}", resolucionId).andExpect(status().isOk());
        personal.post("/api/nombramiento/adjudicaciones/{id}/resolucion", null, adjudicacionId).andExpect(status().isOk());
        personal.post("/api/nombramiento/resoluciones/{id}/envio", null, resolucionId).andExpect(status().isOk());
        director.post("/api/nombramiento/resoluciones/{id}/firma", null, resolucionId).andExpect(status().isOk());
        estado(primero, p12, "RESOLUCION_EMITIDA");

        String hoy = LocalDate.now(java.time.ZoneId.of("America/Lima")).toString();
        primero.post("/api/nombramiento/postulaciones/{id}/toma-posesion",
                "{\"fechaAsuncion\":\"" + hoy + "\",\"codigo\":\"" + primero.codigoFirma("FIRMA_TOMA_POSESION", null) + "\"}", p12)
                .andExpect(status().isConflict()); // falta escalafón
        personal.post("/api/nombramiento/resoluciones/{id}/escalafon", null, resolucionId).andExpect(status().isOk());
        primero.post("/api/nombramiento/postulaciones/{id}/toma-posesion",
                "{\"fechaAsuncion\":\"" + hoy + "\",\"codigo\":\"" + primero.codigoFirma("FIRMA_TOMA_POSESION", null) + "\"}", p12)
                .andExpect(status().isOk());
        estado(primero, p12, "NOMBRADO");

        // ---------------------------------------------------------- trazabilidad y transparencia
        String exp12 = Api.json(primero.get("/api/nombramiento/postulaciones/{id}", p12), "$.expedienteId");
        String linea = primero.get("/api/expedientes/{id}/linea-tiempo", exp12).andReturn().getResponse().getContentAsString();
        List<String> hitos = JsonPath.read(linea, "$[?(@.hito != null)].hito");
        assertThat(hitos).containsExactly("E1", "E2", "E3", "E4", "E5", "E6");

        String eventos = auditor.get("/api/auditoria/eventos?expedienteId={id}&size=200", exp12).andReturn().getResponse().getContentAsString();
        List<String> datosE3 = JsonPath.read(eventos, "$.content[?(@.hito=='E3')].datos");
        assertThat(datosE3.getFirst()).contains("\"documentos\"").contains("TITULO");
        List<String> datosE5 = JsonPath.read(eventos, "$.content[?(@.hito=='E5')].datos");
        assertThat(datosE5.getFirst()).contains("sha256Acta");
        auditor.post("/api/auditoria/verificacion", null).andExpect(jsonPath("$.integra").value(true));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/publico/nombramiento/convocatorias/{id}/meritos/DEFINITIVO", convocatoriaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filas[0].dni").value("****0012"))
                .andExpect(jsonPath("$.cuadro.sha256").isNotEmpty());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/publico/nombramiento/convocatorias/{id}/adjudicaciones", convocatoriaId))
                .andExpect(jsonPath("$[0].plaza").value("T001"))
                .andExpect(jsonPath("$[0].resolucion").isNotEmpty())
                .andExpect(jsonPath("$[0].dni").value("****0012"));
    }

    private void estado(Api api, String postulacionId, String esperado) throws Exception {
        api.get("/api/nombramiento/postulaciones/{id}", postulacionId).andExpect(jsonPath("$.estado").value(esperado));
    }

    private void esperarVerificacion(Api comite, String postulacionId) {
        await().atMost(Duration.ofSeconds(20)).pollInterval(Duration.ofMillis(200)).untilAsserted(() ->
                comite.get("/api/nombramiento/postulaciones/{id}/verificacion", postulacionId)
                        .andExpect(jsonPath("$.verificacion").value("COMPLETA")));
    }
}
