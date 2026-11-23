package pe.gob.dreica.sice.identidad.infraestructura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.identidad.dominio.RepositorioUsuarios;
import pe.gob.dreica.sice.identidad.dominio.Usuario;

class ConvertidorKeycloakTest {

    private final RepositorioUsuarios usuarios = mock(RepositorioUsuarios.class);
    private final ConvertidorKeycloak convertidor = new ConvertidorKeycloak(usuarios);

    @Test
    void reemplazaElSujetoDeKeycloakPorElUsuarioDeSiceYSusPermisos() {
        var usuario = new Usuario("10000007", "Ana", "Auditora", "a@x.pe", null, "hash", null, Instant.now());
        when(usuarios.findByDni("10000007")).thenReturn(Optional.of(usuario));

        var auth = convertidor.convert(token("10000007"));

        Jwt principal = (Jwt) auth.getPrincipal();
        assertThat(principal.getSubject()).isEqualTo(String.valueOf(usuario.getId()));
        assertThat(principal.getClaimAsString(ContextoSeguridad.CLAIM_DNI)).isEqualTo("10000007");
        assertThat(principal.getClaimAsString("iss")).isEqualTo("http://localhost:8081/auth/realms/sice");
        assertThat(auth.getName()).isEqualTo("10000007");
        assertThat(auth.getAuthorities()).extracting(GrantedAuthority::getAuthority).doesNotContain("ROLE_admin");
    }

    @Test
    void rechazaUsuariosQueNoExistenOEstanInactivosEnSice() {
        when(usuarios.findByDni("99999999")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> convertidor.convert(token("99999999"))).isInstanceOf(InvalidBearerTokenException.class);

        var inactivo = new Usuario("10000008", "Op", "Erador", null, null, "hash", null, Instant.now());
        inactivo.cambiarEstado(false);
        when(usuarios.findByDni("10000008")).thenReturn(Optional.of(inactivo));
        assertThatThrownBy(() -> convertidor.convert(token("10000008"))).isInstanceOf(InvalidBearerTokenException.class);
    }

    private static Jwt token(String usuario) {
        return Jwt.withTokenValue("t").header("alg", "RS256")
                .subject("6c1f0c62-0000-4000-8000-keycloak0001")
                .issuer("http://localhost:8081/auth/realms/sice")
                .claim(ConvertidorKeycloak.CLAIM_USUARIO, usuario)
                .claim("realm_access", java.util.Map.of("roles", java.util.List.of("admin")))
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300))
                .build();
    }
}
