package pe.gob.dreica.sice.identidad;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pe.gob.dreica.sice.soporte.PruebaIntegracion;

/** El registro no consulta RENIEC: guarda los nombres que declara el ciudadano. */
@PruebaIntegracion
class RegistroIT {

    @Autowired
    MockMvc mvc;

    private ResultActions registrar(String dni, String nombres, String paterno) throws Exception {
        return mvc.perform(post("/api/publico/registro").contentType(MediaType.APPLICATION_JSON).content("""
                {"dni":"%s","nombres":"%s","apellidoPaterno":"%s","apellidoMaterno":"de la Cruz",
                 "correo":"postulante@example.com","celular":"987654321","contrasena":"ClaveSegura2026",
                 "versionConsentimiento":"2026.1"}""".formatted(dni, nombres, paterno)));
    }

    private static String dniNuevo() {
        // Empieza con 0000: el RENIEC simulado no lo conoce, así que la prueba falla si el registro aún lo consulta.
        return "0000" + ThreadLocalRandom.current().nextInt(1000, 10_000);
    }

    @Test
    void creaLaCuentaConLosNombresDeclaradosSinConsultarReniec() throws Exception {
        String dni = dniNuevo();
        registrar(dni, "  maría   josé ", "Pérez-Albela")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dni").value(dni))
                .andExpect(jsonPath("$.nombres").value("MARÍA JOSÉ"))
                .andExpect(jsonPath("$.apellidos").value("PÉREZ-ALBELA DE LA CRUZ"));

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dni\":\"" + dni + "\",\"contrasena\":\"ClaveSegura2026\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.roles[0]").value("POSTULANTE"));

        registrar(dni, "Otra", "Persona").andExpect(status().isConflict());
    }

    @Test
    void rechazaNombresConNumerosOSimbolos() throws Exception {
        registrar(dniNuevo(), "Juan123", "<script>")
                .andExpect(status().isBadRequest());
    }
}
