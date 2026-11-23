package pe.gob.dreica.sice.soporte;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Atajos para las pruebas de API. */
public final class ClienteApi {

    /** Contraseña de los usuarios de la semilla (application.yml: sice.semilla.contrasena). */
    public static final String CLAVE = "Sice2026!Demo";

    public static final String ADMIN = "10000001";
    public static final String MESA_PARTES = "10000002";
    public static final String COMITE = "10000003";
    public static final String AUDITOR = "10000007";
    public static final String POSTULANTE = "40000001";
    public static final String OTRO_POSTULANTE = "40000002";

    /** PDF mínimo válido (cabecera y marca de fin). */
    public static byte[] pdf(String texto) {
        return ("%PDF-1.4\n% " + texto + "\n1 0 obj << /Type /Catalog >> endobj\ntrailer << /Root 1 0 R >>\n%%EOF\n")
                .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    }

    private ClienteApi() {
    }

    public static String token(MockMvc mvc, String dni) throws Exception {
        String cuerpo = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dni\":\"" + dni + "\",\"contrasena\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(cuerpo, "$.tokenAcceso");
    }

    public static String bearer(MockMvc mvc, String dni) throws Exception {
        return "Bearer " + token(mvc, dni);
    }

    public static String cabecera() {
        return HttpHeaders.AUTHORIZATION;
    }
}
