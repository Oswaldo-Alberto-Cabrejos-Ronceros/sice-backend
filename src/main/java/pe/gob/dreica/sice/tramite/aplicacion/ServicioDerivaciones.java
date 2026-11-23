package pe.gob.dreica.sice.tramite.aplicacion;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.identidad.DirectorioUsuarios;
import pe.gob.dreica.sice.organizacion.DirectorioUnidades;
import pe.gob.dreica.sice.tramite.EventosTramite;
import pe.gob.dreica.sice.tramite.dominio.Derivacion;
import pe.gob.dreica.sice.tramite.dominio.Expediente;
import pe.gob.dreica.sice.tramite.dominio.RepositorioDerivaciones;

@Service
public class ServicioDerivaciones {

    private final ServicioExpedientes expedientes;
    private final RepositorioDerivaciones derivaciones;
    private final DirectorioUnidades unidades;
    private final DirectorioUsuarios usuarios;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;

    public ServicioDerivaciones(ServicioExpedientes expedientes, RepositorioDerivaciones derivaciones,
            DirectorioUnidades unidades, DirectorioUsuarios usuarios, ApplicationEventPublisher eventos, Clock reloj) {
        this.expedientes = expedientes;
        this.derivaciones = derivaciones;
        this.unidades = unidades;
        this.usuarios = usuarios;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    @Transactional
    public Derivacion derivar(UUID expedienteId, UUID aUnidadId, UUID aUsuarioId, String motivo) {
        UsuarioActual actor = ContextoSeguridad.actual();
        Expediente e = expedientes.cargarVisible(expedienteId, actor);
        if (e.cerrado()) {
            throw new ConflictoException("expediente-cerrado", "No se puede derivar un expediente cerrado.");
        }
        derivaciones.findFirstByExpedienteIdAndRecibidoEnIsNull(expedienteId).ifPresent(d -> {
            throw new ConflictoException("derivacion-pendiente",
                    "El expediente tiene una derivación pendiente de recepción.");
        });
        unidades.porId(aUnidadId).orElseThrow(() -> new RecursoNoEncontradoException("Unidad orgánica", aUnidadId));
        if (aUsuarioId != null) {
            var destinatario = usuarios.porId(aUsuarioId)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", aUsuarioId));
            if (!aUnidadId.equals(destinatario.unidadOrganicaId())) {
                throw new ReglaNegocioException("destinatario-otra-unidad",
                        "El destinatario no pertenece a la unidad de destino.");
            }
        }
        var derivacion = derivaciones.save(new Derivacion(e.getId(), e.getUnidadActualId(), aUnidadId, actor.id(),
                aUsuarioId, motivo, reloj.instant().truncatedTo(ChronoUnit.MICROS)));
        eventos.publishEvent(new EventosTramite.ExpedienteDerivado(e.getId(), e.getCodigo(), derivacion.getId(),
                e.getUnidadActualId(), aUnidadId, aUsuarioId, motivo, actor.id()));
        e.derivar(aUnidadId, aUsuarioId);
        return derivacion;
    }

    @Transactional
    public Derivacion recibir(UUID expedienteId, UUID derivacionId) {
        UsuarioActual actor = ContextoSeguridad.actual();
        Expediente e = expedientes.cargarVisible(expedienteId, actor);
        Derivacion d = derivaciones.findById(derivacionId)
                .filter(x -> x.getExpedienteId().equals(expedienteId))
                .orElseThrow(() -> new RecursoNoEncontradoException("Derivación", derivacionId));
        if (!d.pendiente()) {
            throw new ConflictoException("derivacion-recibida", "La derivación ya fue recibida.");
        }
        boolean esDestinatario = actor.id().equals(d.getAUsuarioId())
                || (d.getAUsuarioId() == null && usuarios.porId(actor.id())
                        .map(u -> d.getAUnidadId().equals(u.unidadOrganicaId())).orElse(false));
        if (!esDestinatario) {
            throw new ReglaNegocioException("no-destinatario", "Solo el destinatario puede recibir esta derivación.");
        }
        d.recibir(actor.id(), reloj.instant().truncatedTo(ChronoUnit.MICROS));
        if (e.getResponsableActualId() == null) {
            e.asignarResponsable(actor.id());
        }
        eventos.publishEvent(new EventosTramite.DerivacionRecibida(e.getId(), e.getCodigo(), d.getId(), actor.id()));
        return d;
    }
}
