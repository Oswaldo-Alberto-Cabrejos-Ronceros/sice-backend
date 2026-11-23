package pe.gob.dreica.sice.identidad.api;

import java.time.Clock;
import java.time.Duration;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.identidad.aplicacion.PropiedadesSeguridad;
import pe.gob.dreica.sice.identidad.aplicacion.ServicioAutenticacion;
import pe.gob.dreica.sice.identidad.aplicacion.ServicioUsuarios;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.PerfilDto;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.SesionDto;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.SolicitudLogin;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticación")
class AutenticacionController {

    private final ServicioAutenticacion autenticacion;
    private final ServicioUsuarios usuarios;
    private final PropiedadesSeguridad propiedades;
    private final IdentidadMapper mapper;
    private final Clock reloj;

    AutenticacionController(ServicioAutenticacion autenticacion, ServicioUsuarios usuarios,
            PropiedadesSeguridad propiedades, IdentidadMapper mapper, Clock reloj) {
        this.autenticacion = autenticacion;
        this.usuarios = usuarios;
        this.propiedades = propiedades;
        this.mapper = mapper;
        this.reloj = reloj;
    }

    @PostMapping("/login")
    @Operation(summary = "Inicia sesión con DNI y contraseña")
    ResponseEntity<SesionDto> login(@Valid @RequestBody SolicitudLogin solicitud, HttpServletRequest request) {
        var sesion = autenticacion.iniciarSesion(solicitud.dni(), solicitud.contrasena(), request.getRemoteAddr());
        return respuesta(sesion);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renueva el token de acceso con la cookie de refresco")
    ResponseEntity<SesionDto> refrescar(@CookieValue(name = "${sice.seguridad.cookie-refresco.nombre}", required = false)
            String token, HttpServletRequest request) {
        return respuesta(autenticacion.refrescar(token, request.getRemoteAddr()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Cierra la sesión y revoca el token de refresco")
    ResponseEntity<Void> logout(@CookieValue(name = "${sice.seguridad.cookie-refresco.nombre}", required = false)
            String token) {
        autenticacion.cerrarSesion(token);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString()).build();
    }

    @GetMapping("/yo")
    @Operation(summary = "Perfil y permisos del usuario autenticado")
    PerfilDto yo() {
        return mapper.perfil(usuarios.obtener(ContextoSeguridad.actual().id()));
    }

    private ResponseEntity<SesionDto> respuesta(ServicioAutenticacion.ResultadoSesion sesion) {
        var duracion = Duration.between(reloj.instant(), sesion.refrescoExpiraEn());
        var cuerpo = new SesionDto(sesion.tokenAcceso(), sesion.accesoExpiraEn(), mapper.perfil(sesion.usuario()));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(sesion.tokenRefresco(), duracion).toString())
                .body(cuerpo);
    }

    private ResponseCookie cookie(String valor, Duration duracion) {
        var c = propiedades.cookieRefresco();
        return ResponseCookie.from(c.nombre(), valor)
                .httpOnly(true)
                .secure(c.segura())
                .sameSite("Strict")
                .path(c.ruta())
                .maxAge(duracion)
                .build();
    }
}
