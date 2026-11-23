package pe.gob.dreica.sice.nombramiento.api;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.gob.dreica.sice.compartido.datos.LectorTabla;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.nombramiento.aplicacion.CargaPlazas;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioConvocatorias;

/** Carga de plazas: plantilla Excel, lectura del archivo, revisión fila por fila y guardado (todo o nada). */
@RestController
@RequestMapping("/api/nombramiento")
@Tag(name = "Nombramiento · Plazas")
@PreAuthorize("hasAuthority('NOMBRAMIENTO_GESTIONAR')")
class PlazasController {

    private static final long MAX_ARCHIVO = 5L * 1024 * 1024;
    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final CargaPlazas carga;

    PlazasController(CargaPlazas carga) {
        this.carga = carga;
    }

    record Filas(@NotNull @Size(max = LectorTabla.MAX_FILAS) List<CargaPlazas.@Valid FilaPlaza> filas) {
    }

    @GetMapping("/convocatorias/{id}/plazas/catalogo")
    @Operation(summary = "Valores permitidos (niveles, modalidades, tipos) y especialidades sugeridas")
    CargaPlazas.Catalogo catalogo(@PathVariable UUID id) {
        return carga.catalogo(id);
    }

    @GetMapping("/instituciones")
    @Operation(summary = "Busca instituciones por código modular, nombre o distrito (máximo 20)")
    List<CargaPlazas.InstitucionOpcion> instituciones(@RequestParam(defaultValue = "") String texto) {
        return carga.buscarInstituciones(texto);
    }

    @GetMapping("/convocatorias/{id}/plazas/plantilla")
    @Operation(summary = "Plantilla Excel con listas desplegables y la lista de instituciones")
    ResponseEntity<byte[]> plantilla(@PathVariable UUID id) {
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("plantilla-plazas.xlsx").build().toString())
                .body(carga.plantilla(id));
    }

    @PostMapping(path = "/convocatorias/{id}/plazas/lectura", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Lee un Excel (.xlsx) o CSV y devuelve las filas revisadas; no guarda nada")
    CargaPlazas.Revision leer(@PathVariable UUID id, @RequestPart("archivo") MultipartFile archivo) throws IOException {
        return carga.leer(id, contenido(archivo));
    }

    @PostMapping("/convocatorias/{id}/plazas/revision")
    @Operation(summary = "Revisa las filas (después de corregirlas en pantalla); no guarda nada")
    CargaPlazas.Revision revisar(@PathVariable UUID id, @Valid @RequestBody Filas dto) {
        return carga.revisar(id, dto.filas());
    }

    @PostMapping("/convocatorias/{id}/plazas")
    @Operation(summary = "Guarda las plazas si todas son correctas; si no, devuelve los errores y no guarda nada")
    CargaPlazas.Revision guardar(@PathVariable UUID id, @Valid @RequestBody Filas dto) {
        return carga.guardar(id, dto.filas(), "PANTALLA");
    }

    /** Compatibilidad: carga directa de un archivo (Excel o CSV), todo o nada. */
    @PostMapping(path = "/convocatorias/{id}/plazas/importacion", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ServicioConvocatorias.ResultadoImportacion importar(@PathVariable UUID id,
            @RequestPart("archivo") MultipartFile archivo) throws IOException {
        var leidas = carga.leer(id, contenido(archivo));
        var filas = leidas.filas().stream().map(f -> new CargaPlazas.FilaPlaza(f.fila(), f.codigoPlaza(),
                f.codigoModular(), f.nivel(), f.modalidad(), f.especialidad(), f.tipos(), f.lengua())).toList();
        var r = leidas.conErrores() > 0 ? leidas : carga.guardar(id, filas, "ARCHIVO");
        var errores = r.filas().stream().flatMap(f -> f.errores().values().stream().map(m -> "Fila " + f.fila() + ": " + m))
                .toList();
        return new ServicioConvocatorias.ResultadoImportacion(r.guardadas(), errores);
    }

    private static byte[] contenido(MultipartFile archivo) throws IOException {
        if (archivo.getSize() > MAX_ARCHIVO) {
            throw new ReglaNegocioException("archivo-muy-grande", "El archivo supera los 5 MB.");
        }
        return archivo.getBytes();
    }
}
