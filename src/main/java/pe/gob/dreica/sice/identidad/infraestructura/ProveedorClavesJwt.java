package pe.gob.dreica.sice.identidad.infraestructura;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.ResourceLoader;
import pe.gob.dreica.sice.identidad.aplicacion.PropiedadesSeguridad;

/**
 * Obtiene el par de claves RSA para firmar los JWT. En producción las claves deben venir de archivos
 * PEM montados como secretos; en desarrollo y pruebas se genera un par efímero.
 */
final class ProveedorClavesJwt {

    private static final Logger log = LoggerFactory.getLogger(ProveedorClavesJwt.class);

    private ProveedorClavesJwt() {
    }

    /** @param conKeycloak con Keycloak el backend no emite tokens propios, así que el par efímero basta. */
    static KeyPair obtener(PropiedadesSeguridad.Jwt jwt, boolean conKeycloak, ResourceLoader recursos, Environment entorno) {
        boolean configuradas = jwt.clavePrivada() != null && !jwt.clavePrivada().isBlank();
        if (!configuradas) {
            if (!conKeycloak && entorno.acceptsProfiles(Profiles.of("prod"))) {
                throw new IllegalStateException("En producción se requieren sice.seguridad.jwt.clave-privada y clave-publica");
            }
            log.warn("No se configuraron claves JWT: se genera un par efímero (las sesiones no sobreviven reinicios)");
            return generar();
        }
        try {
            var fabrica = KeyFactory.getInstance("RSA");
            var privada = fabrica.generatePrivate(new PKCS8EncodedKeySpec(leerPem(recursos, jwt.clavePrivada())));
            var publica = fabrica.generatePublic(new X509EncodedKeySpec(leerPem(recursos, jwt.clavePublica())));
            return new KeyPair(publica, privada);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Claves JWT inválidas", e);
        }
    }

    private static KeyPair generar() {
        try {
            var generador = KeyPairGenerator.getInstance("RSA");
            generador.initialize(2048);
            return generador.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] leerPem(ResourceLoader recursos, String ubicacion) {
        try (var entrada = recursos.getResource(ubicacion).getInputStream()) {
            String pem = new String(entrada.readAllBytes(), StandardCharsets.US_ASCII)
                    .replaceAll("-----(BEGIN|END) [A-Z ]+-----", "")
                    .replaceAll("\\s", "");
            return Base64.getDecoder().decode(pem);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer la clave " + ubicacion, e);
        }
    }
}
