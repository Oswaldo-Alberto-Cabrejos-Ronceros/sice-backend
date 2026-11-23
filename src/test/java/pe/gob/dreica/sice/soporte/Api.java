package pe.gob.dreica.sice.soporte;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import java.nio.charset.StandardCharsets;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Cliente de API para pruebas largas: un usuario autenticado y atajos JSON. */
public final class Api {

    private final MockMvc mvc;
    private final String token;
    public final String dni;

    private Api(MockMvc mvc, String dni) throws Exception {
        this.mvc = mvc;
        this.dni = dni;
        this.token = ClienteApi.bearer(mvc, dni);
    }

    public static Api como(MockMvc mvc, String dni) throws Exception {
        return new Api(mvc, dni);
    }

    public ResultActions get(String url, Object... vars) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url, vars)
                .header("Authorization", token));
    }

    public ResultActions post(String url, String json, Object... vars) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(url, vars)
                .header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(json == null ? "{}" : json));
    }

    public ResultActions delete(String url, Object... vars) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(url, vars)
                .header("Authorization", token));
    }

    public ResultActions archivo(String url, String campo, String nombre, byte[] contenido, String requisito, Object... vars)
            throws Exception {
        var req = multipart(url, vars).file(new MockMultipartFile(campo, nombre, "application/octet-stream", contenido))
                .header("Authorization", token);
        if (requisito != null) {
            req.param("requisito", requisito);
        }
        return mvc.perform(req);
    }

    public ResultActions csv(String url, String contenido, Object... vars) throws Exception {
        return archivo(url, "archivo", "datos.csv", contenido.getBytes(StandardCharsets.UTF_8), null, vars);
    }

    public static <T> T json(ResultActions r, String ruta) throws Exception {
        return JsonPath.read(r.andReturn().getResponse().getContentAsString(), ruta);
    }

    /** Pide un código de firma (en pruebas el simulador lo devuelve en la respuesta). */
    public String codigoFirma(String proposito, String celular) throws Exception {
        String cuerpo = celular == null ? "{\"proposito\":\"" + proposito + "\"}"
                : "{\"proposito\":\"" + proposito + "\",\"celular\":\"" + celular + "\"}";
        return json(post("/api/nombramiento/firmas/codigo", cuerpo), "$.codigoVisible");
    }
}
