package pe.gob.dreica.sice.identidad.api;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

final class DtosIdentidad {

    private DtosIdentidad() {
    }

    static final String PATRON_DNI = "\\d{8}";

    record SolicitudLogin(
            @NotBlank @Pattern(regexp = PATRON_DNI, message = "El DNI debe tener 8 dígitos") String dni,
            @NotBlank @Size(max = 128) String contrasena) {
    }

    record SesionDto(String tokenAcceso, Instant expiraEn, PerfilDto usuario) {
    }

    record PerfilDto(UUID id, String dni, String nombres, String apellidos, String correo,
            UUID unidadOrganicaId, List<String> roles, List<String> permisos) {
    }

    record UsuarioDto(UUID id, String dni, String nombres, String apellidos, String correo, String celular,
            boolean activo, Instant bloqueadoHasta, UUID unidadOrganicaId, List<String> roles, Instant creadoEn) {
    }

    record NuevoUsuarioDto(
            @NotBlank @Pattern(regexp = PATRON_DNI, message = "El DNI debe tener 8 dígitos") String dni,
            @NotBlank @Size(max = 120) String nombres,
            @NotBlank @Size(max = 120) String apellidos,
            @NotBlank @Email @Size(max = 160) String correo,
            @Pattern(regexp = "9\\d{8}", message = "El celular debe tener 9 dígitos y empezar con 9") String celular,
            @NotBlank
            @Size(min = 10, max = 72, message = "La contraseña debe tener entre 10 y 72 caracteres")
            @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).*$",
                    message = "La contraseña debe incluir mayúsculas, minúsculas y números")
            String contrasena,
            UUID unidadOrganicaId,
            @NotEmpty Set<@NotBlank String> roles) {
    }

    record RolesUsuario(@NotEmpty Set<@NotBlank String> roles) {
    }

    record CambioEstado(@NotNull Boolean activo) {
    }

    record RolDto(UUID id, String codigo, String nombre, String descripcion, boolean sistema, List<String> permisos) {
    }

    record RolEntrada(
            @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{2,39}", message = "Código en mayúsculas, sin espacios") String codigo,
            @NotBlank @Size(max = 80) String nombre,
            @Size(max = 300) String descripcion,
            @NotNull Set<@NotBlank String> permisos) {
    }

    record PermisoDto(String codigo, String descripcion, String modulo) {
    }

    record TextoConsentimientoDto(String finalidad, String version, String titulo, String contenido) {
    }

    record SolicitudConsentimiento(@NotBlank String finalidad, @NotBlank String version) {
    }

    record ConsentimientoDto(UUID id, String finalidad, String versionTexto, String hashTexto,
            Instant otorgadoEn, Instant revocadoEn) {
    }
}
