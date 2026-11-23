package pe.gob.dreica.sice.tramite.aplicacion;

import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.identidad.DirectorioUsuarios;
import pe.gob.dreica.sice.tramite.dominio.Expediente;

/**
 * Control de acceso a nivel de expediente (evita IDOR). Si el usuario no puede verlo se responde 404,
 * para no revelar que el expediente existe.
 */
@Component
public class PoliticaAcceso {

    private final DirectorioUsuarios directorio;

    public PoliticaAcceso(DirectorioUsuarios directorio) {
        this.directorio = directorio;
    }

    public boolean puedeVer(Expediente e, UsuarioActual u) {
        if (u.tienePermiso(Permisos.EXPEDIENTE_VER_TODOS)
                || u.id().equals(e.getSolicitanteId())
                || u.id().equals(e.getResponsableActualId())) {
            return true;
        }
        return e.getUnidadActualId() != null && directorio.porId(u.id())
                .map(r -> e.getUnidadActualId().equals(r.unidadOrganicaId()))
                .orElse(false);
    }

    public void exigirVer(Expediente e, UsuarioActual u) {
        if (!puedeVer(e, u)) {
            throw new RecursoNoEncontradoException("Expediente", e.getId());
        }
    }

    public boolean esSolicitante(Expediente e, UsuarioActual u) {
        return u.id().equals(e.getSolicitanteId());
    }

    public boolean puedeCargarDocumentos(Expediente e, UsuarioActual u) {
        return !e.cerrado() && u.tienePermiso(Permisos.DOCUMENTO_CARGAR)
                && (esSolicitante(e, u) || u.tienePermiso(Permisos.EXPEDIENTE_VER_TODOS));
    }
}
