package pe.gob.dreica.sice.compartido.seguridad;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import pe.gob.dreica.sice.compartido.error.NoAutorizadoException;

/** Acceso al usuario autenticado y a la IP de la solicitud en curso. */
public final class ContextoSeguridad {

    public static final String CLAIM_DNI = "dni";
    public static final String CLAIM_NOMBRE = "nombre";
    public static final String CLAIM_ROLES = "roles";
    public static final String CLAIM_PERMISOS = "permisos";

    private ContextoSeguridad() {
    }

    public static Optional<UsuarioActual> opcional() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            return Optional.empty();
        }
        return Optional.of(new UsuarioActual(
                UUID.fromString(jwt.getSubject()),
                jwt.getClaimAsString(CLAIM_DNI),
                jwt.getClaimAsString(CLAIM_NOMBRE),
                comoConjunto(jwt.getClaim(CLAIM_ROLES)),
                comoConjunto(jwt.getClaim(CLAIM_PERMISOS))));
    }

    public static UsuarioActual actual() {
        return opcional().orElseThrow(() -> new NoAutorizadoException("no-autenticado", "Debe iniciar sesión."));
    }

    public static UUID idActualONulo() {
        return opcional().map(UsuarioActual::id).orElse(null);
    }

    public static String ipCliente() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest().getRemoteAddr();
        }
        return null;
    }

    private static Set<String> comoConjunto(Object valor) {
        if (valor instanceof Collection<?> c) {
            return c.stream().map(String::valueOf).collect(Collectors.toUnmodifiableSet());
        }
        return Set.of();
    }
}
