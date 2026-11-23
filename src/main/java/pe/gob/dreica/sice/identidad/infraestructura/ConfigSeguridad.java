package pe.gob.dreica.sice.identidad.infraestructura;

import java.io.IOException;
import java.security.KeyPair;
import java.security.interfaces.RSAPublicKey;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import pe.gob.dreica.sice.compartido.error.ManejadorGlobalErrores;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.identidad.aplicacion.PropiedadesKeycloak;
import pe.gob.dreica.sice.identidad.aplicacion.PropiedadesSeguridad;
import pe.gob.dreica.sice.identidad.dominio.RepositorioUsuarios;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
class ConfigSeguridad {

    private static final String[] RUTAS_PUBLICAS = {
            "/api/publico/**", "/actuator/health/**", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html"
    };
    private static final String[] RUTAS_LOGIN_PROPIO = { "/api/auth/login", "/api/auth/refresh", "/api/auth/logout" };

    private final JsonMapper json = JsonMapper.builder().build();

    @Bean
    SecurityFilterChain cadenaSeguridad(HttpSecurity http, PropiedadesKeycloak keycloak,
            Converter<Jwt, AbstractAuthenticationToken> convertidor) throws Exception {
        http
                // API sin estado con token Bearer: no hay cookie de sesión que un sitio externo pueda reutilizar.
                // La cookie de refresco es SameSite=Strict y solo llega a /api/auth.
                .csrf(csrf -> csrf.disable())
                .cors(cors -> { })
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h
                        .contentSecurityPolicy(c -> c.policyDirectives(
                                "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; "
                                        + "object-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'"))
                        .frameOptions(f -> f.deny())
                        .httpStrictTransportSecurity(s -> s.maxAgeInSeconds(31_536_000).includeSubDomains(true))
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy",
                                "camera=(), microphone=(), geolocation=(), payment=(), usb=()"))
                        .addHeaderWriter(new StaticHeadersWriter("Cross-Origin-Opener-Policy", "same-origin"))
                        .addHeaderWriter(new StaticHeadersWriter("Cross-Origin-Resource-Policy", "same-origin")))
                .authorizeHttpRequests(a -> {
                    if (keycloak.habilitado()) {
                        // Con Keycloak no hay contraseñas propias: el formulario de SICE queda deshabilitado.
                        a.requestMatchers(RUTAS_LOGIN_PROPIO).denyAll();
                    } else {
                        a.requestMatchers(HttpMethod.POST, RUTAS_LOGIN_PROPIO).permitAll();
                    }
                    // Métricas para Prometheus: el proxy público (nginx) solo expone /api, nunca /actuator.
                    a.requestMatchers(RUTAS_PUBLICAS).permitAll()
                            .requestMatchers(HttpMethod.GET, "/actuator/prometheus").permitAll()
                            .anyRequest().authenticated();
                })
                .oauth2ResourceServer(o -> o
                        .jwt(j -> j.jwtAuthenticationConverter(convertidor))
                        .authenticationEntryPoint((req, res, ex) -> escribir(res, HttpStatus.UNAUTHORIZED,
                                "no-autenticado", "Debe iniciar sesión o su sesión expiró."))
                        .accessDeniedHandler((req, res, ex) -> escribir(res, HttpStatus.FORBIDDEN,
                                "acceso-denegado", "No tiene permiso para realizar esta acción.")));
        return http.build();
    }

    @Bean
    Converter<Jwt, AbstractAuthenticationToken> convertidorToken(PropiedadesKeycloak keycloak, RepositorioUsuarios usuarios) {
        return keycloak.habilitado() ? new ConvertidorKeycloak(usuarios) : convertidorAutoridades();
    }

    /** Autoridades = permisos del token + roles con prefijo ROLE_. */
    static JwtAuthenticationConverter convertidorAutoridades() {
        var convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(ConfigSeguridad::autoridades);
        return convertidor;
    }

    static Collection<GrantedAuthority> autoridades(Jwt jwt) {
        List<GrantedAuthority> resultado = new ArrayList<>();
        List<String> permisos = jwt.getClaimAsStringList(ContextoSeguridad.CLAIM_PERMISOS);
        if (permisos != null) {
            permisos.forEach(p -> resultado.add(new SimpleGrantedAuthority(p)));
        }
        List<String> roles = jwt.getClaimAsStringList(ContextoSeguridad.CLAIM_ROLES);
        if (roles != null) {
            roles.forEach(r -> resultado.add(new SimpleGrantedAuthority("ROLE_" + r)));
        }
        return resultado;
    }

    @Bean
    PasswordEncoder codificadorContrasenas() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    KeyPair clavesJwt(PropiedadesSeguridad propiedades, PropiedadesKeycloak keycloak, ResourceLoader recursos,
            Environment entorno) {
        return ProveedorClavesJwt.obtener(propiedades.jwt(), keycloak.habilitado(), recursos, entorno);
    }

    @Bean
    JwtEncoder codificadorJwt(KeyPair claves) {
        RSAKey jwk = new RSAKey.Builder((RSAPublicKey) claves.getPublic())
                .privateKey(claves.getPrivate())
                .keyID("sice-jwt")
                .build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
    }

    @Bean
    JwtDecoder decodificadorJwt(KeyPair claves, PropiedadesSeguridad propiedades, PropiedadesKeycloak keycloak) {
        if (keycloak.habilitado()) {
            // Las claves se descargan de Keycloak la primera vez que llega un token (no al arrancar).
            var decodificador = NimbusJwtDecoder.withJwkSetUri(keycloak.jwkSetUri()).build();
            decodificador.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    JwtValidators.createDefaultWithIssuer(keycloak.emisor()), audiencia(keycloak.audiencia())));
            return decodificador;
        }
        var decodificador = NimbusJwtDecoder.withPublicKey((RSAPublicKey) claves.getPublic()).build();
        decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer(propiedades.jwt().emisor()));
        return decodificador;
    }

    /** Exige que el token haya sido emitido para esta API (evita aceptar tokens de otros clientes del realm). */
    static OAuth2TokenValidator<Jwt> audiencia(String esperada) {
        return jwt -> jwt.getAudience() != null && jwt.getAudience().contains(esperada)
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "El token no es para esta API", null));
    }

    @Bean
    CorsConfigurationSource configuracionCors(PropiedadesSeguridad propiedades) {
        var config = new CorsConfiguration();
        config.setAllowedOrigins(propiedades.origenesPermitidos());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setExposedHeaders(List.of("Content-Disposition"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        var fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/api/**", config);
        return fuente;
    }

    private void escribir(HttpServletResponse respuesta, HttpStatus estado, String codigo, String detalle)
            throws IOException {
        ProblemDetail pd = ManejadorGlobalErrores.problema(estado, codigo, detalle);
        respuesta.setStatus(estado.value());
        respuesta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        if (estado == HttpStatus.UNAUTHORIZED) {
            respuesta.setHeader("WWW-Authenticate", "Bearer");
        }
        json.writeValue(respuesta.getOutputStream(), Map.of(
                "type", pd.getType().toString(), "title", pd.getTitle(), "status", pd.getStatus(),
                "detail", pd.getDetail()));
    }
}
