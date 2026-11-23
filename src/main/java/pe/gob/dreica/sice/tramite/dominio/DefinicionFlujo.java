package pe.gob.dreica.sice.tramite.dominio;

import java.util.List;
import java.util.Map;

import pe.gob.dreica.sice.organizacion.UnidadPlazo;

/** Definición completa de un tipo de trámite tal como se recibe por la API o una migración. */
public record DefinicionFlujo(
        String codigo,
        String nombre,
        String sigla,
        String descripcion,
        String unidadInicialCodigo,
        boolean permiteInicioCiudadano,
        List<EstadoDef> estados,
        List<HitoDef> hitos,
        List<TransicionDef> transiciones,
        List<RequisitoDef> requisitos) {

    public record EstadoDef(String codigo, String nombre, boolean inicial, boolean esFinal, boolean publico,
            boolean atiendeSolicitante, Integer plazoCantidad, UnidadPlazo plazoUnidad, Integer alertaPrevia) {
    }

    public record HitoDef(String codigo, String nombre) {
    }

    public record TransicionDef(String accion, String nombre, String origen, String destino, String permiso,
            boolean soloSolicitante, boolean requiereChecklistCompleto, boolean requiereComentario,
            boolean emiteCargo, String hito) {
    }

    public record RequisitoDef(String codigo, String nombre, String descripcion, boolean obligatorio,
            Map<String, Object> condicion, String servicioVerificacion) {
    }
}
