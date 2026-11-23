package pe.gob.dreica.sice.identidad.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.identidad.aplicacion.ServicioRegistro;

@RestController
@Tag(name = "Registro de ciudadanos")
class RegistroController {

    /** Letras (con tildes y ñ), espacios, apóstrofo y guion: "D'ANGELO", "PÉREZ-ALBELA". Los espacios sobrantes se recortan. */
    static final String NOMBRE = "^\\s*\\p{L}[\\p{L} '\\-]*$";

    private final ServicioRegistro servicio;

    RegistroController(ServicioRegistro servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/api/publico/registro")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea la cuenta de un postulante con los datos que declara")
    RegistroCreado registrar(@Valid @RequestBody SolicitudRegistro dto, HttpServletRequest request) {
        var u = servicio.registrar(dto.dni(), dto.nombres(), dto.apellidoPaterno(), dto.apellidoMaterno(),
                dto.correo(), dto.celular(), dto.contrasena(), dto.versionConsentimiento(), request.getRemoteAddr());
        return new RegistroCreado(u.getDni(), u.getNombres(), u.getApellidos());
    }

    record SolicitudRegistro(
            @NotBlank @Pattern(regexp = "\\d{8}", message = "El DNI debe tener 8 dígitos") String dni,
            @NotBlank @Size(max = 120) @Pattern(regexp = NOMBRE, message = "Use solo letras y espacios") String nombres,
            @NotBlank @Size(max = 59) @Pattern(regexp = NOMBRE, message = "Use solo letras y espacios") String apellidoPaterno,
            @NotBlank @Size(max = 59) @Pattern(regexp = NOMBRE, message = "Use solo letras y espacios") String apellidoMaterno,
            @NotBlank @Email @Size(max = 160) String correo,
            @NotBlank @Pattern(regexp = "9\\d{8}", message = "El celular debe tener 9 dígitos y empezar con 9") String celular,
            @NotBlank
            @Size(min = 10, max = 72, message = "La contraseña debe tener entre 10 y 72 caracteres")
            @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).*$",
                    message = "La contraseña debe incluir mayúsculas, minúsculas y números")
            String contrasena,
            @NotBlank(message = "Debe aceptar el tratamiento de datos personales") String versionConsentimiento) {
    }

    record RegistroCreado(String dni, String nombres, String apellidos) {
    }
}
