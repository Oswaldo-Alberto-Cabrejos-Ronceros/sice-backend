package pe.gob.dreica.sice.identidad.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import pe.gob.dreica.sice.compartido.error.NoAutorizadoException;
import pe.gob.dreica.sice.identidad.EventosIdentidad;
import pe.gob.dreica.sice.identidad.dominio.RepositorioSesiones;
import pe.gob.dreica.sice.identidad.dominio.RepositorioUsuarios;
import pe.gob.dreica.sice.identidad.dominio.SesionRefresco;
import pe.gob.dreica.sice.identidad.dominio.Usuario;

class ServicioAutenticacionTest {

    private final Instant ahora = Instant.parse("2026-10-18T15:00:00Z");
    private final BCryptPasswordEncoder codificador = new BCryptPasswordEncoder(4);
    private final RepositorioUsuarios usuarios = mock(RepositorioUsuarios.class);
    private final RepositorioSesiones sesiones = mock(RepositorioSesiones.class);
    private final EmisorTokens emisor = mock(EmisorTokens.class);
    private final ApplicationEventPublisher eventos = mock(ApplicationEventPublisher.class);
    private ServicioAutenticacion servicio;
    private Usuario usuario;

    @BeforeEach
    void preparar() {
        var propiedades = new PropiedadesSeguridad(
                new PropiedadesSeguridad.Jwt("https://sice.test", Duration.ofMinutes(15), Duration.ofHours(8), null, null),
                5, Duration.ofMinutes(15), new PropiedadesSeguridad.Cookie("sice_refresh", false, "/api/auth"), List.of());
        servicio = new ServicioAutenticacion(usuarios, sesiones, codificador, emisor, propiedades, eventos,
                Clock.fixed(ahora, ZoneOffset.UTC));
        usuario = new Usuario("12345678", "Ana", "Pérez", null, null, codificador.encode("Clave2026!"), null, ahora);
        when(usuarios.findByDni("12345678")).thenReturn(Optional.of(usuario));
        when(emisor.emitir(any(), any())).thenReturn(new EmisorTokens.TokenAcceso("jwt", ahora.plusSeconds(900)));
        when(sesiones.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void credencialesCorrectasAbrenSesion() {
        var resultado = servicio.iniciarSesion("12345678", "Clave2026!", "10.0.0.1");
        assertThat(resultado.tokenAcceso()).isEqualTo("jwt");
        assertThat(resultado.tokenRefresco()).hasSizeGreaterThan(30);
        verify(eventos).publishEvent(any(EventosIdentidad.InicioSesionExitoso.class));
        // Solo se persiste el hash del token de refresco, nunca el token.
        var captor = ArgumentCaptor.forClass(SesionRefresco.class);
        verify(sesiones).save(captor.capture());
        assertThat(captor.getValue().getExpiraEn()).isEqualTo(ahora.plus(Duration.ofHours(8)));
    }

    @Test
    void dniInexistenteYClaveIncorrectaDanElMismoMensaje() {
        assertThatThrownBy(() -> servicio.iniciarSesion("99999999", "x", null))
                .isInstanceOf(NoAutorizadoException.class)
                .hasMessage(ServicioAutenticacion.MENSAJE_CREDENCIALES);
        assertThatThrownBy(() -> servicio.iniciarSesion("12345678", "incorrecta", null))
                .hasMessage(ServicioAutenticacion.MENSAJE_CREDENCIALES);
    }

    @Test
    void cincoFallosBloqueanAunConLaClaveCorrecta() {
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> servicio.iniciarSesion("12345678", "incorrecta", null));
        }
        assertThatThrownBy(() -> servicio.iniciarSesion("12345678", "Clave2026!", null))
                .isInstanceOf(NoAutorizadoException.class)
                .hasMessageContaining("bloqueada");
    }

    @Test
    void enmascaraElDniEnLaBitacora() {
        assertThat(ServicioAutenticacion.enmascarar("12345678")).isEqualTo("****5678");
    }
}
