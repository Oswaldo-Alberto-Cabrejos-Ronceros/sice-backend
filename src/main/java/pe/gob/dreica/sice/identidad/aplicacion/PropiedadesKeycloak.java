package pe.gob.dreica.sice.identidad.aplicacion;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Perfil opcional {@code keycloak}: Keycloak autentica (usuario = DNI) y SICE-DREI conserva la autorización
 * (roles y permisos en su base de datos).
 *
 * @param emisor    {@code iss} de los tokens tal como lo ve el navegador (p. ej. http://localhost:8081/auth/realms/sice)
 * @param jwkSetUri URL de las claves públicas, alcanzable desde el backend (red interna de Docker)
 * @param audiencia valor exigido en {@code aud}; lo agrega el mapeador de audiencia del cliente en el realm
 * @param cliente   cliente público OIDC que usa el SPA (flujo Authorization Code + PKCE)
 */
@ConfigurationProperties("sice.seguridad.keycloak")
public record PropiedadesKeycloak(boolean habilitado, String emisor, String jwkSetUri, String audiencia, String cliente) {
}
