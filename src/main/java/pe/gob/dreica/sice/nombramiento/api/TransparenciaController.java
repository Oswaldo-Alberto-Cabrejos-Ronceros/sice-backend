package pe.gob.dreica.sice.nombramiento.api;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import pe.gob.dreica.sice.nombramiento.aplicacion.ConsultasNombramiento;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioConvocatorias;
import pe.gob.dreica.sice.nombramiento.dominio.CuadroMeritos;
import pe.gob.dreica.sice.nombramiento.infraestructura.EmisorEventosSala;

/** Publicaciones del concurso sin iniciar sesión. Solo datos minimizados (DNI enmascarado, sin contacto ni domicilio). */
@RestController
@RequestMapping("/api/publico/nombramiento")
@Tag(name = "Nombramiento · Transparencia")
class TransparenciaController {

    private final ServicioConvocatorias convocatorias;
    private final ConsultasNombramiento consultas;
    private final EmisorEventosSala emisor;

    TransparenciaController(ServicioConvocatorias convocatorias, ConsultasNombramiento consultas, EmisorEventosSala emisor) {
        this.convocatorias = convocatorias;
        this.consultas = consultas;
        this.emisor = emisor;
    }

    @GetMapping("/convocatorias")
    List<Vistas.ConvocatoriaDto> convocatorias() {
        return convocatorias.listar().stream().map(Vistas.ConvocatoriaDto::de).toList();
    }

    @GetMapping("/convocatorias/{id}/plazas")
    List<ConsultasNombramiento.PlazaPublica> plazas(@PathVariable UUID id) {
        return consultas.plazasPublicas(id);
    }

    @GetMapping("/convocatorias/{id}/resultados")
    List<ConsultasNombramiento.ResultadoPublico> resultados(@PathVariable UUID id) {
        return consultas.resultadosExamen(id);
    }

    @GetMapping("/convocatorias/{id}/meritos/{tipo}")
    Map<String, Object> meritos(@PathVariable UUID id, @PathVariable CuadroMeritos.Tipo tipo) {
        return Map.of("cuadro", consultas.metadatosCuadro(id, tipo), "filas", consultas.cuadro(id, tipo, true));
    }

    @GetMapping("/convocatorias/{id}/adjudicaciones")
    List<ConsultasNombramiento.AdjudicacionPublica> adjudicaciones(@PathVariable UUID id) {
        return consultas.adjudicacionesPublicas(id);
    }

    @GetMapping("/convocatorias/{id}/sala")
    ConsultasNombramiento.EstadoSala sala(@PathVariable UUID id) {
        return consultas.sala(id, false);
    }

    @GetMapping(path = "/convocatorias/{id}/eventos", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Señales en tiempo real de la sala de adjudicación (Server-Sent Events)")
    SseEmitter eventos(@PathVariable UUID id) {
        return emisor.suscribir(id);
    }
}
