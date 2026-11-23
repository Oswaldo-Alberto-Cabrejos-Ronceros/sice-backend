package pe.gob.dreica.sice.indicadores.api;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.gob.dreica.sice.indicadores.aplicacion.ServicioIndicadores;
import pe.gob.dreica.sice.indicadores.aplicacion.ServicioLineaBase;

@RestController
@RequestMapping("/api/indicadores")
@Tag(name = "Indicadores (KPI)")
class IndicadoresController {

    private final ServicioIndicadores indicadores;
    private final ServicioLineaBase lineaBase;
    private final pe.gob.dreica.sice.indicadores.aplicacion.Exportacion exportacion;

    IndicadoresController(ServicioIndicadores indicadores, ServicioLineaBase lineaBase,
            pe.gob.dreica.sice.indicadores.aplicacion.Exportacion exportacion) {
        this.indicadores = indicadores;
        this.lineaBase = lineaBase;
        this.exportacion = exportacion;
    }

    @GetMapping("/tipos")
    @PreAuthorize("hasAuthority('INDICADORES_VER')")
    List<Map<String, Object>> tipos() {
        return indicadores.tipos();
    }

    @GetMapping("/resumen")
    @PreAuthorize("hasAuthority('INDICADORES_VER')")
    @Operation(summary = "KPI de tiempo, trazabilidad y transparencia, con comparación AS-IS vs. TO-BE")
    ServicioIndicadores.Resumen resumen(@RequestParam String tipoTramite,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return indicadores.resumen(tipoTramite, desde, hasta);
    }

    @GetMapping("/ficha")
    @PreAuthorize("hasAuthority('INDICADORES_VER')")
    @Operation(summary = "Ficha de registro de tiempo y trazabilidad (formato csv o xlsx)")
    ResponseEntity<byte[]> ficha(@RequestParam String tipoTramite,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "csv") String formato) {
        var archivo = exportacion.ficha(tipoTramite, desde, hasta, formato);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(archivo.tipoContenido()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(archivo.nombre()).build().toString())
                .body(archivo.contenido());
    }

    @GetMapping("/linea-base")
    @PreAuthorize("hasAuthority('INDICADORES_VER')")
    List<Map<String, Object>> lineaBase() {
        return lineaBase.resumen();
    }

    @PostMapping(path = "/linea-base", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('INDICADORES_LINEA_BASE')")
    @Operation(summary = "Importa expedientes del proceso manual (AS-IS) desde CSV; todo o nada")
    ServicioLineaBase.Resultado importar(@RequestPart("archivo") MultipartFile archivo) throws IOException {
        return lineaBase.importar(archivo.getBytes());
    }

    @DeleteMapping("/linea-base")
    @PreAuthorize("hasAuthority('INDICADORES_LINEA_BASE')")
    Map<String, Long> eliminar(@RequestParam String tipoTramite) {
        return Map.of("eliminados", lineaBase.eliminar(tipoTramite));
    }
}
