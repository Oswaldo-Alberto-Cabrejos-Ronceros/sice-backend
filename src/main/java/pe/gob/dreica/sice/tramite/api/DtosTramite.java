package pe.gob.dreica.sice.tramite.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import pe.gob.dreica.sice.organizacion.UnidadPlazo;

final class DtosTramite {

    private DtosTramite() {
    }

    record NuevoExpediente(
            @NotBlank String tipoTramite,
            @NotBlank @Size(max = 300) String asunto,
            @Pattern(regexp = "\\d{8}", message = "El DNI debe tener 8 dígitos") String dniSolicitante,
            Map<String, Object> atributos) {
    }

    record ExpedienteFila(UUID id, String codigo, String tipoTramite, String asunto, String estado,
            String estadoCodigo, Instant abiertoEn, Instant venceEn, boolean vencido, boolean cerrado) {
    }

    record Referencia(UUID id, String codigo, String nombre) {
    }

    record ExpedienteDetalle(
            UUID id, String codigo, Referencia tipoTramite, String asunto, Referencia estado, boolean estadoFinal,
            Referencia unidadActual, Referencia responsableActual, Referencia solicitante,
            Instant abiertoEn, Instant venceEn, boolean vencido, Instant cerradoEn,
            List<ItemChecklistDto> checklist, List<AccionDto> acciones, DerivacionPendienteDto derivacionPendiente,
            boolean puedeCargarDocumentos, boolean puedeDerivar, boolean puedeEmitirCargo) {
    }

    record ItemChecklistDto(String codigo, String nombre, String descripcion, boolean obligatorio, boolean cumplido) {
    }

    record AccionDto(String accion, String nombre, String destino, boolean requiereComentario, boolean habilitada,
            String motivo) {
    }

    record DerivacionPendienteDto(UUID id, String unidadDestino, String motivo, Instant derivadoEn,
            boolean puedoRecibir) {
    }

    record SolicitudTransicion(@NotBlank String accion, @Size(max = 2000) String comentario) {
    }

    record SolicitudDerivacion(@NotNull UUID unidadDestinoId, UUID usuarioDestinoId,
            @NotBlank @Size(max = 1000) String motivo) {
    }

    record SolicitudCargo(@Size(max = 300) String motivo) {
    }

    record CargoDto(UUID id, String numeroRegistro, String motivo, Instant emitidoEn, UUID versionDocumentoId,
            String sha256) {
    }

    record DocumentoDto(UUID documentoId, String requisitoCodigo, boolean generado, List<VersionDto> versiones) {
    }

    record VersionDto(UUID versionId, int numero, String nombreArchivo, long tamano, String sha256,
            Instant cargadoEn) {
    }

    record VersionCargadaDto(UUID versionId, int numero, String sha256, long tamano, boolean posibleDuplicado) {
    }

    record TipoTramiteResumen(UUID id, String codigo, int version, String nombre, String sigla, boolean activo,
            boolean permiteInicioCiudadano) {
    }

    record TipoTramiteDetalle(UUID id, String codigo, int version, String nombre, String sigla, String descripcion,
            boolean activo, boolean permiteInicioCiudadano, List<EstadoDto> estados, List<TransicionDto> transiciones,
            List<RequisitoDto> requisitos, List<HitoDto> hitos) {
    }

    record EstadoDto(String codigo, String nombre, boolean inicial, boolean esFinal, boolean publico,
            boolean atiendeSolicitante, Integer plazoCantidad, UnidadPlazo plazoUnidad) {
    }

    record TransicionDto(String accion, String nombre, String origen, String destino, String permiso,
            boolean soloSolicitante, boolean requiereChecklistCompleto, boolean requiereComentario,
            boolean emiteCargo, String hito) {
    }

    record RequisitoDto(String codigo, String nombre, String descripcion, boolean obligatorio, String condicion,
            String servicioVerificacion) {
    }

    record HitoDto(String codigo, String nombre) {
    }

    record DefinicionDto(
            @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{2,59}") String codigo,
            @NotBlank @Size(max = 150) String nombre,
            @NotBlank @Pattern(regexp = "[A-Z]{2,6}") String sigla,
            @Size(max = 1000) String descripcion,
            String unidadInicialCodigo,
            boolean permiteInicioCiudadano,
            @NotEmpty List<@Valid EstadoEntrada> estados,
            List<@Valid HitoDto> hitos,
            @NotEmpty List<@Valid TransicionEntrada> transiciones,
            List<@Valid RequisitoEntrada> requisitos) {
    }

    record EstadoEntrada(@NotBlank String codigo, @NotBlank String nombre, boolean inicial, boolean esFinal,
            boolean publico, boolean atiendeSolicitante, Integer plazoCantidad, UnidadPlazo plazoUnidad, Integer alertaPrevia) {
    }

    record TransicionEntrada(@NotBlank String accion, @NotBlank String nombre, @NotBlank String origen,
            @NotBlank String destino, @NotBlank String permiso, boolean soloSolicitante,
            boolean requiereChecklistCompleto, boolean requiereComentario, boolean emiteCargo, String hito) {
    }

    record RequisitoEntrada(@NotBlank String codigo, @NotBlank String nombre, String descripcion, boolean obligatorio,
            Map<String, Object> condicion, String servicioVerificacion) {
    }
}
