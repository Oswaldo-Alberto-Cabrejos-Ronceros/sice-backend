package pe.gob.dreica.sice.nombramiento.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import pe.gob.dreica.sice.nombramiento.dominio.Convocatoria;
import pe.gob.dreica.sice.organizacion.UnidadPlazo;

/** Cuerpos de las solicitudes del módulo, validados en el servidor. */
final class Solicitudes {

    private Solicitudes() {
    }

    record Parametros(
            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal notaMinima,
            @NotNull @DecimalMin("0") @DecimalMax("1") BigDecimal pesoExamen,
            @NotNull @DecimalMin("0") @DecimalMax("1") BigDecimal pesoExpediente,
            @NotNull @DecimalMin("0") @DecimalMax("50") BigDecimal bonifDiscapacidad,
            @NotNull @DecimalMin("0") @DecimalMax("50") BigDecimal bonifFfaa,
            @NotEmpty List<@NotBlank String> sedesExamen,
            Instant fechaExamen,
            @Min(0) int plazoReclamosCantidad,
            @NotNull UnidadPlazo plazoReclamosUnidad,
            @Min(1) @Max(120) int duracionTurnoMin,
            @Min(30) @Max(3600) int tiempoConfirmacionSeg,
            @Min(1) @Max(20) int turnosSimultaneos,
            @Min(0) @Max(300) int trasladoMin,
            @Min(0) @Max(300) int trasladoMax,
            Instant inicioAdjudicacion) {

        Convocatoria.Parametros dominio() {
            return new Convocatoria.Parametros(notaMinima, pesoExamen, pesoExpediente, bonifDiscapacidad, bonifFfaa,
                    sedesExamen, fechaExamen, plazoReclamosCantidad, plazoReclamosUnidad, duracionTurnoMin,
                    tiempoConfirmacionSeg, turnosSimultaneos, trasladoMin, trasladoMax, inicioAdjudicacion);
        }
    }

    record NuevaConvocatoria(
            @NotBlank @Pattern(regexp = "[A-Z0-9-]{4,30}") String codigo,
            @NotBlank @Size(max = 200) String nombre,
            @Min(2024) @Max(2100) int anio,
            @NotNull @jakarta.validation.Valid Parametros parametros) {
    }

    record CambioFase(@NotNull Convocatoria.Fase fase) {
    }

    record Inscripcion(
            @NotBlank @Pattern(regexp = "9\\d{8}", message = "El celular debe tener 9 dígitos y empezar con 9") String celular,
            @NotBlank @Email String correo,
            @NotBlank @Size(max = 200) String institucionFormacion,
            @Min(1960) int anioEgreso,
            @NotBlank String especialidad,
            @NotBlank String nivel,
            @NotBlank String modalidad,
            @NotNull UUID ugelId,
            @NotNull Set<@Pattern(regexp = "EIB|RELIGIOSA|FRONTERA") String> tiposPlaza,
            boolean discapacidad,
            boolean licenciadoFfaa,
            @NotBlank @Pattern(regexp = "\\d{6}", message = "El código de firma tiene 6 dígitos") String codigoFirma) {
    }

    record SolicitudCodigo(@NotBlank String proposito, @Pattern(regexp = "9\\d{8}") String celular) {
    }

    record CodigoFirma(@NotBlank @Pattern(regexp = "\\d{6}", message = "El código de firma tiene 6 dígitos") String codigo) {
    }

    record DecisionAlerta(boolean confirmar, @NotBlank @Size(max = 1000) String motivo) {
    }

    record NuevaObservacion(@NotBlank String requisito, @NotBlank @Size(max = 1000) String descripcion) {
    }

    record Comentario(@NotBlank @Size(max = 2000) String comentario) {
    }

    record Conformidad(@NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal puntajeExpediente,
            @NotBlank @Size(max = 2000) String motivo) {
    }

    record Vinculo(@Pattern(regexp = "\\d{8}") String dni, @Size(max = 120) String apellidos,
            @NotBlank @Size(max = 60) String parentesco) {
    }

    record NuevoReclamo(@NotBlank @Size(min = 20, max = 3000) String fundamento) {
    }

    record ResolucionReclamo(boolean fundado, @NotBlank @Size(max = 3000) String respuesta,
            @DecimalMin("0") @DecimalMax("100") BigDecimal puntajeExpedienteCorregido) {
    }

    record Reserva(@NotNull UUID plazaId) {
    }

    record FirmaActa(@Pattern(regexp = "\\d{6}") String codigo, boolean conformidadPresencial) {
    }

    record Motivo(@NotBlank @Size(max = 2000) String motivo) {
    }

    record TomaPosesion(@NotNull LocalDate fechaAsuncion, @NotBlank @Pattern(regexp = "\\d{6}") String codigo) {
    }
}
