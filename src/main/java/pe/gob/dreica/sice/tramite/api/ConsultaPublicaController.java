package pe.gob.dreica.sice.tramite.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.compartido.qr.GeneradorQr;
import pe.gob.dreica.sice.tramite.aplicacion.ServicioConsultas;

@RestController
@RequestMapping("/api/publico/expedientes")
@Validated
@Tag(name = "Consulta pública")
class ConsultaPublicaController {

    private static final String PATRON_CODIGO = "(?i)DREI-\\d{4}-[A-Z]{2,6}-\\d{6}";

    private final ServicioConsultas consultas;
    private final String urlConsulta;

    ConsultaPublicaController(ServicioConsultas consultas, @Value("${sice.portal.url-consulta}") String urlConsulta) {
        this.consultas = consultas;
        this.urlConsulta = urlConsulta;
    }

    @GetMapping("/{codigo}")
    @Operation(summary = "Estado de un expediente por su código, sin datos personales")
    ServicioConsultas.ConsultaPublica consultar(@PathVariable @Pattern(regexp = PATRON_CODIGO) String codigo) {
        return consultas.consultaPublica(codigo);
    }

    @GetMapping(value = "/{codigo}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Código QR que enlaza a la consulta pública del expediente")
    ResponseEntity<byte[]> qr(@PathVariable @Pattern(regexp = PATRON_CODIGO) String codigo) {
        consultas.consultaPublica(codigo);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .body(GeneradorQr.png(urlConsulta + "?codigo=" + codigo.toUpperCase(), 300));
    }
}
