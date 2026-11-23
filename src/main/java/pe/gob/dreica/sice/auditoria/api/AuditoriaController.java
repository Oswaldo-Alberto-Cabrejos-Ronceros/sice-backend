package pe.gob.dreica.sice.auditoria.api;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.auditoria.aplicacion.VerificadorCadena;
import pe.gob.dreica.sice.auditoria.dominio.EventoAuditoria;
import pe.gob.dreica.sice.auditoria.dominio.RepositorioEventos;

@RestController
@RequestMapping("/api/auditoria")
@Tag(name = "Auditoría")
class AuditoriaController {

    private final RepositorioEventos eventos;
    private final VerificadorCadena verificador;

    AuditoriaController(RepositorioEventos eventos, VerificadorCadena verificador) {
        this.eventos = eventos;
        this.verificador = verificador;
    }

    @GetMapping("/eventos")
    @PreAuthorize("hasAuthority('AUDITORIA_CONSULTAR')")
    @Transactional(readOnly = true)
    Page<EventoDto> eventos(@RequestParam(required = false) UUID expedienteId,
            @RequestParam(required = false) String accion,
            @RequestParam(required = false) Instant desde,
            @RequestParam(required = false) Instant hasta,
            @PageableDefault(size = 50, sort = "secuencia", direction = Sort.Direction.DESC) Pageable pagina) {
        Specification<EventoAuditoria> filtro = (r, q, cb) -> cb.conjunction();
        if (expedienteId != null) {
            filtro = filtro.and((r, q, cb) -> cb.equal(r.get("expedienteId"), expedienteId));
        }
        if (accion != null && !accion.isBlank()) {
            filtro = filtro.and((r, q, cb) -> cb.equal(r.get("accion"), accion));
        }
        if (desde != null) {
            filtro = filtro.and((r, q, cb) -> cb.greaterThanOrEqualTo(r.<Instant>get("selloTiempo"), desde));
        }
        if (hasta != null) {
            filtro = filtro.and((r, q, cb) -> cb.lessThan(r.<Instant>get("selloTiempo"), hasta));
        }
        return eventos.findAll(filtro, pagina).map(EventoDto::de);
    }

    @PostMapping("/verificacion")
    @PreAuthorize("hasAuthority('AUDITORIA_VERIFICAR')")
    @Operation(summary = "Recorre la cadena de hashes y reporta el primer eslabón roto, si lo hay")
    VerificadorCadena.ResultadoVerificacion verificar() {
        return verificador.verificar();
    }

    record EventoDto(long secuencia, Instant selloTiempo, UUID actorId, String actorRoles, String accion,
            String tipoRecurso, String recursoId, UUID expedienteId, String hito, String datos, String hashPrevio,
            String hash) {
        static EventoDto de(EventoAuditoria e) {
            return new EventoDto(e.getSecuencia(), e.getSelloTiempo(), e.getActorId(), e.getActorRoles(),
                    e.getAccion(), e.getTipoRecurso(), e.getRecursoId(), e.getExpedienteId(), e.getHito(),
                    e.getDatos(), e.getHashPrevio(), e.getHash());
        }
    }
}
