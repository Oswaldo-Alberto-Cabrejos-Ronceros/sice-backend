package pe.gob.dreica.sice.identidad.api;

import java.util.Map;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.identidad.aplicacion.PropiedadesKeycloak;

/** Le dice al SPA cómo autenticar: con el formulario propio o redirigiendo a Keycloak (OIDC + PKCE). */
@RestController
@Tag(name = "Autenticación")
class ConfiguracionPublicaController {

    private final PropiedadesKeycloak keycloak;

    ConfiguracionPublicaController(PropiedadesKeycloak keycloak) {
        this.keycloak = keycloak;
    }

    @GetMapping("/api/publico/configuracion")
    @Operation(summary = "Modo de autenticación que debe usar el portal")
    Map<String, Object> configuracion() {
        if (!keycloak.habilitado()) {
            return Map.of("autenticacion", Map.of("modo", "interno"));
        }
        return Map.of("autenticacion", Map.of("modo", "oidc", "emisor", keycloak.emisor(), "cliente", keycloak.cliente()));
    }
}
