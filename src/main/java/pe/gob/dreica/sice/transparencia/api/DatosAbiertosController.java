package pe.gob.dreica.sice.transparencia.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.compartido.datos.Csv;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.transparencia.ConjuntoDatos;
import pe.gob.dreica.sice.transparencia.aplicacion.CatalogoDatosAbiertos;

/** P-15: catálogo de datos abiertos (metadatos tipo DCAT simplificado) y descarga en CSV o JSON. */
@RestController
@RequestMapping("/api/publico/datos-abiertos")
@Tag(name = "Datos abiertos")
class DatosAbiertosController {

    private final CatalogoDatosAbiertos catalogo;

    DatosAbiertosController(CatalogoDatosAbiertos catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping
    @Operation(summary = "Catálogo de conjuntos de datos abiertos")
    Map<String, Object> catalogo() {
        return Map.of("publicador", CatalogoDatosAbiertos.PUBLICADOR, "licencia", CatalogoDatosAbiertos.LICENCIA,
                "conjuntos", catalogo.listar().stream().map(Metadatos::de).toList());
    }

    @GetMapping("/{id}")
    Metadatos metadatos(@PathVariable String id) {
        return Metadatos.de(buscar(id));
    }

    @GetMapping("/{id}/datos.json")
    Map<String, Object> json(@PathVariable String id) {
        ConjuntoDatos c = buscar(id);
        return Map.of("conjunto", Metadatos.de(c), "licencia", CatalogoDatosAbiertos.LICENCIA, "datos", c.filas());
    }

    @GetMapping("/{id}/datos.csv")
    ResponseEntity<byte[]> csv(@PathVariable String id) {
        ConjuntoDatos c = buscar(id);
        List<String> cabecera = c.campos().stream().map(ConjuntoDatos.Campo::nombre).toList();
        List<List<Object>> filas = new ArrayList<>();
        for (Map<String, Object> f : c.filas()) {
            List<Object> fila = new ArrayList<>();
            cabecera.forEach(campo -> fila.add(f.get(campo)));
            filas.add(fila);
        }
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(id + ".csv").build().toString())
                .body(Csv.escribir(cabecera, filas));
    }

    private ConjuntoDatos buscar(String id) {
        return catalogo.buscar(id).orElseThrow(() -> new RecursoNoEncontradoException("Conjunto de datos", id));
    }

    record Metadatos(String id, String titulo, String descripcion, String tema, String frecuencia, String publicador,
            String licencia, List<ConjuntoDatos.Campo> campos, List<String> formatos) {
        static Metadatos de(ConjuntoDatos c) {
            return new Metadatos(c.id(), c.titulo(), c.descripcion(), c.tema(), c.frecuencia(), CatalogoDatosAbiertos.PUBLICADOR,
                    CatalogoDatosAbiertos.LICENCIA, c.campos(), List.of("csv", "json"));
        }
    }
}
