package pe.gob.dreica.sice.identidad;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import pe.gob.dreica.sice.soporte.ClienteApi;
import pe.gob.dreica.sice.soporte.PruebaIntegracion;

@PruebaIntegracion
class AutenticacionIT {

    @Autowired
    MockMvc mvc;

    private org.springframework.test.web.servlet.ResultActions login(String dni, String clave) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"dni\":\"" + dni + "\",\"contrasena\":\"" + clave + "\"}"));
    }

    @Test
    void loginCorrectoEntregaTokenPermisosYCookieHttpOnly() throws Exception {
        login(ClienteApi.MESA_PARTES, ClienteApi.CLAVE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenAcceso").isNotEmpty())
                .andExpect(jsonPath("$.usuario.roles", hasItem("MESA_PARTES")))
                .andExpect(jsonPath("$.usuario.permisos", hasItem("EXPEDIENTE_DERIVAR")))
                .andExpect(cookie().httpOnly("sice_refresh", true))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")));
    }

    @Test
    void credencialesInvalidasDevuelvenProblemDetail() throws Exception {
        login(ClienteApi.MESA_PARTES, "incorrecta")
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Content-Type", containsString("application/problem+json")))
                .andExpect(jsonPath("$.type").value("https://sice.dreica.gob.pe/problemas/credenciales-invalidas"))
                .andExpect(jsonPath("$.detail").value("DNI o contraseña incorrectos."));
    }

    @Test
    void validaElFormatoDelDni() throws Exception {
        login("123", "x")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("dni"));
    }

    @Test
    void sinTokenResponde401YSinPermisoResponde403() throws Exception {
        mvc.perform(get("/api/admin/usuarios")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/usuarios").header("Authorization", ClienteApi.bearer(mvc, ClienteApi.POSTULANTE)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("https://sice.dreica.gob.pe/problemas/acceso-denegado"));
        mvc.perform(get("/api/admin/usuarios").header("Authorization", ClienteApi.bearer(mvc, ClienteApi.ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void elRefrescoRotaElTokenYNoPermiteReutilizarlo() throws Exception {
        Cookie original = login(ClienteApi.COMITE, ClienteApi.CLAVE).andReturn().getResponse().getCookie("sice_refresh");
        mvc.perform(post("/api/auth/refresh").cookie(original))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenAcceso").isNotEmpty());
        mvc.perform(post("/api/auth/refresh").cookie(original))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void perfilDelUsuarioAutenticado() throws Exception {
        mvc.perform(get("/api/auth/yo").header("Authorization", ClienteApi.bearer(mvc, ClienteApi.AUDITOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dni").value(ClienteApi.AUDITOR))
                .andExpect(jsonPath("$.permisos", hasItem("AUDITORIA_VERIFICAR")));
    }
}
