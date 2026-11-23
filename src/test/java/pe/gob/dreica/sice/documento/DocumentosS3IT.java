package pe.gob.dreica.sice.documento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import pe.gob.dreica.sice.soporte.Api;
import pe.gob.dreica.sice.soporte.ClienteApi;
import pe.gob.dreica.sice.soporte.PruebaIntegracion;
import pe.gob.dreica.sice.soporte.ServidorS3Falso;

/** Con sice.archivos.almacen=s3 los documentos se suben al bucket y se descargan desde él, por la API de siempre. */
@PruebaIntegracion
class DocumentosS3IT {

    static final ServidorS3Falso S3 = new ServidorS3Falso("sice-pruebas");

    @DynamicPropertySource
    static void almacenS3(DynamicPropertyRegistry registro) {
        registro.add("sice.archivos.almacen", () -> "s3");
        registro.add("sice.archivos.s3.bucket", () -> "sice-pruebas");
        registro.add("sice.archivos.s3.endpoint", S3::url);
        registro.add("sice.archivos.s3.ruta-completa", () -> "true");
        registro.add("sice.archivos.s3.prefijo", () -> "documentos");
        registro.add("sice.archivos.s3.clave-acceso", () -> "prueba");
        registro.add("sice.archivos.s3.clave-secreta", () -> "prueba");
    }

    @AfterAll
    static void detener() {
        S3.close();
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;

    @Test
    void elPdfSeGuardaEnElBucketYSeDescargaIgual() throws Exception {
        Api postulante = Api.como(mvc, ClienteApi.POSTULANTE);
        String id = Api.json(postulante.post("/api/expedientes",
                "{\"tipoTramite\":\"TRAMITE_GENERAL\",\"asunto\":\"Prueba de almacenamiento S3\",\"atributos\":{}}"), "$.id");
        byte[] pdf = ClienteApi.pdf("FUT-en-S3");
        postulante.archivo("/api/expedientes/{id}/documentos", "archivo", "FUT.pdf", pdf, "FUT", id)
                .andExpect(status().isCreated());

        var version = jdbc.sql("""
                select v.id, v.ruta from version_documento v join documento d on d.id = v.documento_id where d.expediente_id = ?
                """).param(UUID.fromString(id)).query((r, n) -> new String[] {r.getString(1), r.getString(2)}).single();

        assertThat(S3.objetos).containsKey("documentos/" + version[1]);
        assertThat(S3.objetos.get("documentos/" + version[1])).isEqualTo(pdf);
        byte[] descargado = postulante.get("/api/expedientes/{id}/documentos/{v}/contenido", id, version[0])
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(descargado).isEqualTo(pdf);
    }

    @Test
    void elAdministradorVeQueElCorreoEstaSimuladoYPuedeProbarlo() throws Exception {
        Api admin = Api.como(mvc, ClienteApi.ADMIN);
        admin.get("/api/admin/correo").andExpect(status().isOk())
                .andExpect(jsonPath("$.modo").value(org.hamcrest.Matchers.startsWith("simulado")));
        admin.post("/api/admin/correo/prueba", "{\"destinatario\":\"prueba@correo.pe\"}").andExpect(status().isOk());
        admin.post("/api/admin/correo/prueba", "{\"destinatario\":\"no-es-correo\"}").andExpect(status().isBadRequest());
        Api.como(mvc, ClienteApi.POSTULANTE).get("/api/admin/correo").andExpect(status().isForbidden());
    }
}
