package pe.gob.dreica.sice.identidad.infraestructura;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.identidad.dominio.RepositorioRoles;
import pe.gob.dreica.sice.identidad.dominio.RepositorioUsuarios;
import pe.gob.dreica.sice.identidad.dominio.Usuario;
import pe.gob.dreica.sice.integracion.ServicioReniec;

/**
 * Crea los usuarios de prueba por rol (solo perfiles dev y test). Se hace en Java y no en SQL para
 * que las contraseñas se codifiquen con el mismo BCrypt que usa la aplicación.
 *
 * SEED DESACTIVADO: Se comenta @Component para evitar que en cada despertar (cold start) de
 * Google Cloud Run se verifiquen e inserten los 39 usuarios en Supabase, reduciendo la latencia de arranque.
 * Para reactivar el seed de usuarios, simplemente descomente la anotación @Component abajo.
 */
// @Component
@Profile({"dev", "test"})
class SemillaUsuariosDev implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SemillaUsuariosDev.class);

    private final RepositorioUsuarios usuarios;
    private final RepositorioRoles roles;
    private final PasswordEncoder codificador;
    private final JdbcClient jdbc;
    private final Clock reloj;
    private final String contrasena;
    private final ServicioReniec reniec;

    SemillaUsuariosDev(RepositorioUsuarios usuarios, RepositorioRoles roles, PasswordEncoder codificador,
            JdbcClient jdbc, Clock reloj, @Value("${sice.semilla.contrasena}") String contrasena, ServicioReniec reniec) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.codificador = codificador;
        this.jdbc = jdbc;
        this.reloj = reloj;
        this.contrasena = contrasena;
        this.reniec = reniec;
    }

    private record Semilla(String dni, String nombres, String apellidos, String unidad, List<String> roles) {
    }

    private static final List<Semilla> SEMILLAS = List.of(
            new Semilla("10000001", "Ana", "Administradora Sistemas", "DREI-OTI", List.of("ADMIN")),
            new Semilla("10000002", "Mario", "Mesa Partes", "DREI-MP", List.of("MESA_PARTES")),
            new Semilla("10000003", "Carla", "Comité Evaluación", "UGEL-ICA", List.of("COMITE")),
            new Semilla("10000004", "Jorge", "Comité Evaluación", "UGEL-ICA", List.of("COMITE")),
            new Semilla("10000005", "Patricia", "Personal Escalafón", "DREI-PER", List.of("PERSONAL")),
            new Semilla("10000006", "Ricardo", "Director Regional", "DREI-DIR", List.of("DIRECTOR")),
            new Semilla("10000007", "Lucía", "Auditora Control", "DREI-OCI", List.of("AUDITOR")),
            new Semilla("10000008", "Óscar", "Operador Adjudicación", "UGEL-ICA", List.of("OPERADOR_ADJUDICACION")),
            new Semilla("10000009", "Teresa", "Comité Vínculos", "UGEL-ICA", List.of("COMITE")));

    /** Postulantes 40000001..40000030: nombres desde RENIEC simulado para que la verificación sea coherente. */
    private static final int POSTULANTES = 30;

    private static String titulo(String texto) {
        var sb = new StringBuilder();
        for (String palabra : texto.toLowerCase().split(" ")) {
            if (!palabra.isEmpty()) {
                sb.append(sb.isEmpty() ? "" : " ").append(Character.toUpperCase(palabra.charAt(0))).append(palabra.substring(1));
            }
        }
        return sb.toString();
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String hash = codificador.encode(contrasena);
        int creados = 0;
        for (Semilla s : SEMILLAS) {
            if (usuarios.existsByDni(s.dni())) {
                continue;
            }
            UUID unidad = s.unidad() == null ? null : jdbc.sql("select id from unidad_organica where codigo = ?")
                    .param(s.unidad()).query(UUID.class).optional().orElse(null);
            var usuario = new Usuario(s.dni(), s.nombres(), s.apellidos(),
                    "u" + s.dni() + "@sice.test", "9" + s.dni(), hash, unidad, reloj.instant());
            usuario.reemplazarRoles(new HashSet<>(roles.findByCodigoIn(s.roles())));
            usuarios.save(usuario);
            creados++;
        }
        var postulante = roles.findByCodigoIn(List.of("POSTULANTE"));
        for (int i = 1; i <= POSTULANTES; i++) {
            String dni = "4%07d".formatted(i);
            if (usuarios.existsByDni(dni)) {
                continue;
            }
            var p = reniec.consultar(dni).orElseThrow();
            var usuario = new Usuario(dni, titulo(p.nombres()), titulo(p.apellidos()), "u" + dni + "@sice.test",
                    "9" + dni, hash, null, reloj.instant());
            usuario.reemplazarRoles(new HashSet<>(postulante));
            usuarios.save(usuario);
            creados++;
        }
        if (creados > 0) {
            log.info("Semilla: {} usuarios de prueba creados", creados);
        }
    }
}
