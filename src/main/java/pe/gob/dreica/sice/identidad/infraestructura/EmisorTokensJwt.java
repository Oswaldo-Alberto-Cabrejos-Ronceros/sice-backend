package pe.gob.dreica.sice.identidad.infraestructura;

import java.time.Instant;
import java.util.List;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.identidad.aplicacion.EmisorTokens;
import pe.gob.dreica.sice.identidad.aplicacion.PropiedadesSeguridad;
import pe.gob.dreica.sice.identidad.dominio.Usuario;

@Component
class EmisorTokensJwt implements EmisorTokens {

    private final JwtEncoder codificador;
    private final PropiedadesSeguridad propiedades;

    EmisorTokensJwt(JwtEncoder codificador, PropiedadesSeguridad propiedades) {
        this.codificador = codificador;
        this.propiedades = propiedades;
    }

    @Override
    public TokenAcceso emitir(Usuario usuario, Instant ahora) {
        Instant expira = ahora.plus(propiedades.jwt().duracionAcceso());
        var claims = JwtClaimsSet.builder()
                .issuer(propiedades.jwt().emisor())
                .subject(usuario.getId().toString())
                .issuedAt(ahora)
                .expiresAt(expira)
                .claim(ContextoSeguridad.CLAIM_DNI, usuario.getDni())
                .claim(ContextoSeguridad.CLAIM_NOMBRE, usuario.nombreCompleto())
                .claim(ContextoSeguridad.CLAIM_ROLES, List.copyOf(usuario.codigosRol()))
                .claim(ContextoSeguridad.CLAIM_PERMISOS, List.copyOf(usuario.permisos()))
                .build();
        var cabecera = JwsHeader.with(SignatureAlgorithm.RS256).build();
        String valor = codificador.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
        return new TokenAcceso(valor, expira);
    }
}
