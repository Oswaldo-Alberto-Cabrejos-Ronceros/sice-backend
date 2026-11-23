package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.compartido.config.ConfigReloj;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.nombramiento.EventosNombramiento;
import pe.gob.dreica.sice.nombramiento.dominio.Convocatoria;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioConvocatorias;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPostulaciones;

/** Utilidades comunes de los servicios del módulo: reloj, carga con 404, autorización por dueño y auditoría. */
@Component
public class Soporte {

    public static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ConfigReloj.ZONA_LIMA);
    public static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ConfigReloj.ZONA_LIMA);

    private final Clock reloj;
    private final RepositorioConvocatorias convocatorias;
    private final RepositorioPostulaciones postulaciones;
    private final ApplicationEventPublisher eventos;

    public Soporte(Clock reloj, RepositorioConvocatorias convocatorias, RepositorioPostulaciones postulaciones,
            ApplicationEventPublisher eventos) {
        this.reloj = reloj;
        this.convocatorias = convocatorias;
        this.postulaciones = postulaciones;
        this.eventos = eventos;
    }

    public Instant ahora() {
        return reloj.instant().truncatedTo(ChronoUnit.MICROS);
    }

    public Convocatoria convocatoria(UUID id) {
        return convocatorias.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Convocatoria", id));
    }

    public Postulacion postulacion(UUID id) {
        return postulaciones.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Postulación", id));
    }

    /** El dueño o personal con alguno de los permisos indicados. A los demás se responde 404 (no se revela). */
    public Postulacion postulacionVisible(UUID id, UsuarioActual actor, String... permisosPersonal) {
        Postulacion p = postulacion(id);
        if (p.getUsuarioId().equals(actor.id()) || actor.tienePermiso("EXPEDIENTE_VER_TODOS")) {
            return p;
        }
        for (String permiso : permisosPersonal) {
            if (actor.tienePermiso(permiso)) {
                return p;
            }
        }
        throw new RecursoNoEncontradoException("Postulación", id);
    }

    public Postulacion postulacionPropia(UUID id, UsuarioActual actor) {
        Postulacion p = postulacion(id);
        if (!p.getUsuarioId().equals(actor.id())) {
            throw new RecursoNoEncontradoException("Postulación", id);
        }
        return p;
    }

    public void auditar(String accion, String tipoRecurso, String recursoId, UUID expedienteId, Map<String, Object> datos) {
        eventos.publishEvent(new EventosNombramiento.AccionRegistrada(accion, tipoRecurso, recursoId, expedienteId,
                datos, ContextoSeguridad.idActualONulo()));
    }

    public void publicar(Object evento) {
        eventos.publishEvent(evento);
    }
}
