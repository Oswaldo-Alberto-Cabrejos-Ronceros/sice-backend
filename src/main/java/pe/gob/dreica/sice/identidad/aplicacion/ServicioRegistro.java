package pe.gob.dreica.sice.identidad.aplicacion;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.identidad.EventosIdentidad;
import pe.gob.dreica.sice.identidad.RegistroConsentimientos;
import pe.gob.dreica.sice.identidad.dominio.RepositorioRoles;
import pe.gob.dreica.sice.identidad.dominio.RepositorioUsuarios;
import pe.gob.dreica.sice.identidad.dominio.Usuario;

/**
 * Registro en línea del ciudadano. No hay acceso a RENIEC: el ciudadano escribe sus nombres y apellidos tal como
 * figuran en su DNI, y el Comité los contrasta con la copia del DNI que adjunta al postular. El consentimiento es
 * obligatorio.
 */
@Service
public class ServicioRegistro {

    private final RepositorioUsuarios usuarios;
    private final RepositorioRoles roles;
    private final ServicioConsentimiento consentimientos;
    private final PasswordEncoder codificador;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;

    public ServicioRegistro(RepositorioUsuarios usuarios, RepositorioRoles roles,
            ServicioConsentimiento consentimientos, PasswordEncoder codificador, ApplicationEventPublisher eventos,
            Clock reloj) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.consentimientos = consentimientos;
        this.codificador = codificador;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    @Transactional
    public Usuario registrar(String dni, String nombres, String apellidoPaterno, String apellidoMaterno, String correo,
            String celular, String contrasena, String versionConsentimiento, String ip) {
        if (usuarios.existsByDni(dni)) {
            throw new ConflictoException("dni-registrado", "Ya existe una cuenta con este DNI. Inicie sesión.");
        }
        String apellidos = normalizar(apellidoPaterno) + " " + normalizar(apellidoMaterno);
        var usuario = new Usuario(dni, normalizar(nombres), apellidos.strip(), correo, celular,
                codificador.encode(contrasena), null, reloj.instant());
        usuario.reemplazarRoles(Set.copyOf(roles.findByCodigoIn(List.of("POSTULANTE"))));
        usuarios.save(usuario);
        consentimientos.otorgar(usuario.getId(), RegistroConsentimientos.FINALIDAD_TRAMITES, versionConsentimiento, ip);
        eventos.publishEvent(new EventosIdentidad.UsuarioCreado(usuario.getId(), List.of("POSTULANTE"), usuario.getId()));
        return usuario;
    }

    /** Mayúsculas y espacios simples, como en el DNI ("  maría  josé " → "MARÍA JOSÉ"). */
    private static String normalizar(String texto) {
        return texto == null ? "" : texto.strip().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
    }
}
