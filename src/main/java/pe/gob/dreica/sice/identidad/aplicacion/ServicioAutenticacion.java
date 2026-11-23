package pe.gob.dreica.sice.identidad.aplicacion;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.NoAutorizadoException;
import pe.gob.dreica.sice.compartido.hash.Hashes;
import pe.gob.dreica.sice.identidad.EventosIdentidad;
import pe.gob.dreica.sice.identidad.dominio.RepositorioSesiones;
import pe.gob.dreica.sice.identidad.dominio.RepositorioUsuarios;
import pe.gob.dreica.sice.identidad.dominio.SesionRefresco;
import pe.gob.dreica.sice.identidad.dominio.Usuario;

@Service
public class ServicioAutenticacion {

    static final String MENSAJE_CREDENCIALES = "DNI o contraseña incorrectos.";

    private final RepositorioUsuarios usuarios;
    private final RepositorioSesiones sesiones;
    private final PasswordEncoder codificador;
    private final EmisorTokens emisor;
    private final PropiedadesSeguridad propiedades;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;
    private final SecureRandom aleatorio = new SecureRandom();
    /** Hash BCrypt de relleno: iguala el tiempo de respuesta cuando el DNI no existe. */
    private final String hashRelleno;

    public ServicioAutenticacion(RepositorioUsuarios usuarios, RepositorioSesiones sesiones,
            PasswordEncoder codificador, EmisorTokens emisor, PropiedadesSeguridad propiedades,
            ApplicationEventPublisher eventos, Clock reloj) {
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.codificador = codificador;
        this.emisor = emisor;
        this.propiedades = propiedades;
        this.eventos = eventos;
        this.reloj = reloj;
        this.hashRelleno = codificador.encode(java.util.UUID.randomUUID().toString());
    }

    /** Los fallos se confirman (no hay rollback) para que el contador de intentos y la bitácora persistan. */
    @Transactional(noRollbackFor = NoAutorizadoException.class)
    public ResultadoSesion iniciarSesion(String dni, String contrasena, String ip) {
        Instant ahora = reloj.instant();
        var encontrado = usuarios.findByDni(dni);
        if (encontrado.isEmpty()) {
            codificador.matches(contrasena, hashRelleno);
            throw fallo(dni, "USUARIO_INEXISTENTE", ip);
        }
        Usuario usuario = encontrado.get();
        if (!usuario.isActivo()) {
            throw fallo(dni, "USUARIO_INACTIVO", ip);
        }
        if (usuario.estaBloqueado(ahora)) {
            eventos.publishEvent(new EventosIdentidad.InicioSesionFallido(enmascarar(dni), "CUENTA_BLOQUEADA", ip));
            throw new NoAutorizadoException("cuenta-bloqueada",
                    "La cuenta está bloqueada temporalmente por intentos fallidos. Intente más tarde.");
        }
        if (!codificador.matches(contrasena, usuario.getHashContrasena())) {
            boolean bloqueada = usuario.registrarFallo(ahora, propiedades.maximoIntentos(), propiedades.duracionBloqueo());
            throw fallo(dni, bloqueada ? "CONTRASENA_INCORRECTA_BLOQUEO" : "CONTRASENA_INCORRECTA", ip);
        }
        usuario.registrarExito();
        eventos.publishEvent(new EventosIdentidad.InicioSesionExitoso(usuario.getId(), ip));
        return abrirSesion(usuario, ahora, ip);
    }

    /** Rota el token de refresco: el anterior queda revocado aunque siga vigente. */
    @Transactional(noRollbackFor = NoAutorizadoException.class)
    public ResultadoSesion refrescar(String tokenRefresco, String ip) {
        Instant ahora = reloj.instant();
        SesionRefresco sesion = buscarSesion(tokenRefresco)
                .filter(s -> s.vigente(ahora))
                .orElseThrow(() -> new NoAutorizadoException("sesion-expirada", "La sesión expiró. Inicie sesión de nuevo."));
        sesion.revocar(ahora);
        Usuario usuario = usuarios.findById(sesion.getUsuarioId())
                .filter(Usuario::isActivo)
                .orElseThrow(() -> new NoAutorizadoException("sesion-expirada", "La sesión expiró. Inicie sesión de nuevo."));
        return abrirSesion(usuario, ahora, ip);
    }

    @Transactional
    public void cerrarSesion(String tokenRefresco) {
        Instant ahora = reloj.instant();
        buscarSesion(tokenRefresco).ifPresent(s -> {
            s.revocar(ahora);
            eventos.publishEvent(new EventosIdentidad.SesionCerrada(s.getUsuarioId()));
        });
    }

    private java.util.Optional<SesionRefresco> buscarSesion(String token) {
        if (token == null || token.isBlank()) {
            return java.util.Optional.empty();
        }
        return sesiones.findByHashToken(Hashes.sha256(token));
    }

    private ResultadoSesion abrirSesion(Usuario usuario, Instant ahora, String ip) {
        var acceso = emisor.emitir(usuario, ahora);
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String refresco = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expiraRefresco = ahora.plus(propiedades.jwt().duracionRefresco());
        sesiones.save(new SesionRefresco(usuario.getId(), Hashes.sha256(refresco), ahora, expiraRefresco, ip));
        return new ResultadoSesion(acceso.valor(), acceso.expiraEn(), refresco, expiraRefresco, usuario);
    }

    private NoAutorizadoException fallo(String dni, String motivo, String ip) {
        eventos.publishEvent(new EventosIdentidad.InicioSesionFallido(enmascarar(dni), motivo, ip));
        return new NoAutorizadoException("credenciales-invalidas", MENSAJE_CREDENCIALES);
    }

    static String enmascarar(String dni) {
        if (dni == null || dni.length() < 4) {
            return "****";
        }
        return "****" + dni.substring(dni.length() - 4);
    }

    public record ResultadoSesion(String tokenAcceso, Instant accesoExpiraEn, String tokenRefresco,
            Instant refrescoExpiraEn, Usuario usuario) {
    }
}
