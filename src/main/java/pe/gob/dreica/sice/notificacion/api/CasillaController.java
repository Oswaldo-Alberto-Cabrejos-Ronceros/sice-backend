package pe.gob.dreica.sice.notificacion.api;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.notificacion.aplicacion.ServicioNotificaciones;
import pe.gob.dreica.sice.notificacion.dominio.Notificacion;

/** Casilla electrónica del usuario autenticado. Cada usuario solo ve sus propias notificaciones. */
@RestController
@RequestMapping("/api/casilla")
@Tag(name = "Casilla electrónica")
class CasillaController {

    private final ServicioNotificaciones servicio;

    CasillaController(ServicioNotificaciones servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    Page<Aviso> listar(@RequestParam(defaultValue = "false") boolean soloNoLeidas, @PageableDefault(size = 20) Pageable pagina) {
        return servicio.casilla(ContextoSeguridad.actual().id(), soloNoLeidas, pagina).map(Aviso::de);
    }

    @GetMapping("/no-leidas")
    Map<String, Long> noLeidas() {
        return Map.of("cantidad", servicio.noLeidas(ContextoSeguridad.actual().id()));
    }

    @PostMapping("/{id}/lectura")
    @Operation(summary = "Marca la notificación como leída (acuse de lectura registrado en la bitácora)")
    Aviso leer(@PathVariable UUID id) {
        return Aviso.de(servicio.marcarLeida(ContextoSeguridad.actual().id(), id));
    }

    @PostMapping("/lectura")
    Map<String, Integer> leerTodas() {
        return Map.of("marcadas", servicio.marcarTodasLeidas(ContextoSeguridad.actual().id()));
    }

    record Aviso(UUID id, String tipo, String asunto, String cuerpo, UUID expedienteId, Instant creadaEn, Instant leidaEn) {
        static Aviso de(Notificacion n) {
            return new Aviso(n.getId(), n.getTipo(), n.getAsunto(), n.getCuerpo(), n.getExpedienteId(), n.getCreadaEn(), n.getLeidaEn());
        }
    }
}
