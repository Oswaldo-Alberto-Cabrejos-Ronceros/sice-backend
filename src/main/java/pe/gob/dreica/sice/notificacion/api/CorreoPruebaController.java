package pe.gob.dreica.sice.notificacion.api;

import java.util.Map;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.mail.MailException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.integracion.ServicioCorreo;

/** Permite al administrador comprobar que el correo saliente funciona antes de depender de él. */
@RestController
@RequestMapping("/api/admin/correo")
@Tag(name = "Notificaciones")
@PreAuthorize("hasAuthority('USUARIO_ADMINISTRAR')")
class CorreoPruebaController {

    private static final Logger log = LoggerFactory.getLogger(CorreoPruebaController.class);
    private final ServicioCorreo correo;

    CorreoPruebaController(ServicioCorreo correo) {
        this.correo = correo;
    }

    record SolicitudPrueba(@NotBlank @Email(message = "Ingrese un correo válido") String destinatario) {
    }

    @GetMapping
    @Operation(summary = "Cómo se envían hoy los correos")
    Map<String, String> estado() {
        return Map.of("modo", correo.modo(), "remitente", correo.remitente());
    }

    @PostMapping("/prueba")
    @Operation(summary = "Envía un correo de prueba y devuelve el error del servidor SMTP si falla")
    Map<String, String> probar(@Valid @RequestBody SolicitudPrueba solicitud) {
        log.info("Correo de prueba solicitado por {} hacia {}", ContextoSeguridad.actual().dni(), solicitud.destinatario());
        try {
            correo.enviar(solicitud.destinatario(), "Prueba de correo de SICE-DREI",
                    "Este es un correo de prueba enviado desde el panel de administración de SICE-DREI.\n\n"
                            + "Si lo recibió, el envío de notificaciones por correo está funcionando.");
        } catch (MailException e) {
            Throwable causa = NestedExceptionUtils.getMostSpecificCause(e);
            throw new ReglaNegocioException("correo-fallido", "El servidor de correo rechazó el envío: " + causa.getMessage());
        }
        return Map.of("modo", correo.modo(), "destinatario", solicitud.destinatario());
    }
}
