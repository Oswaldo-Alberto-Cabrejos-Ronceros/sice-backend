package pe.gob.dreica.sice.identidad.infraestructura;

import java.util.List;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.identidad.dominio.RepositorioUsuarios;
import pe.gob.dreica.sice.identidad.dominio.Usuario;

/**
 * Traduce un token de Keycloak al principal interno: identifica al usuario por {@code preferred_username}
 * (su DNI) y toma roles y permisos de la base de datos de SICE-DREI. Así el resto del sistema
 * ({@code ContextoSeguridad}, {@code @PreAuthorize}, bitácora) no distingue de dónde vino el token, y los
 * roles siguen administrándose en SICE sin recompilar ni tocar el realm.
 */
final class ConvertidorKeycloak implements Converter<Jwt, AbstractAuthenticationToken> {

    static final String CLAIM_USUARIO = "preferred_username";

    private final RepositorioUsuarios usuarios;

    ConvertidorKeycloak(RepositorioUsuarios usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt externo) {
        String dni = externo.getClaimAsString(CLAIM_USUARIO);
        Usuario usuario = (dni == null ? java.util.Optional.<Usuario>empty() : usuarios.findByDni(dni))
                .filter(Usuario::isActivo)
                .orElseThrow(() -> new InvalidBearerTokenException("El usuario no está habilitado en SICE-DREI"));
        Jwt interno = Jwt.withTokenValue(externo.getTokenValue())
                .headers(h -> h.putAll(externo.getHeaders()))
                .claims(c -> c.putAll(externo.getClaims()))
                .subject(usuario.getId().toString())
                .claim(ContextoSeguridad.CLAIM_DNI, usuario.getDni())
                .claim(ContextoSeguridad.CLAIM_NOMBRE, usuario.nombreCompleto())
                .claim(ContextoSeguridad.CLAIM_ROLES, List.copyOf(usuario.codigosRol()))
                .claim(ContextoSeguridad.CLAIM_PERMISOS, List.copyOf(usuario.permisos()))
                .build();
        return new JwtAuthenticationToken(interno, ConfigSeguridad.autoridades(interno), usuario.getDni());
    }
}
