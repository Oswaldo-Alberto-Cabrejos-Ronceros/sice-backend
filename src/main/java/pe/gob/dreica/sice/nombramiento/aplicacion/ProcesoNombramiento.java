package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPostulaciones;
import pe.gob.dreica.sice.tramite.EventosTramite;
import pe.gob.dreica.sice.tramite.spi.DefinicionProceso;
import pe.gob.dreica.sice.tramite.spi.ProveedorAtributos;

/** Registro del proceso en el motor y atributos que alimentan el checklist dinámico. */
@Component
class ProcesoNombramiento implements DefinicionProceso, ProveedorAtributos {

    private final RepositorioPostulaciones postulaciones;

    ProcesoNombramiento(RepositorioPostulaciones postulaciones) {
        this.postulaciones = postulaciones;
    }

    @Override
    public String codigoTipoTramite() {
        return Nombramiento.TIPO;
    }

    @Override
    public Set<String> hitosMedibles() {
        return Set.of("E1", "E2", "E3", "E4", "E5", "E6");
    }

    /** {@code tipoPlaza} (EIB, RELIGIOSA, FRONTERA), {@code discapacidad} y {@code licenciadoFfaa} activan requisitos. */
    @Override
    public Map<String, Object> atributos(UUID expedienteId) {
        return postulaciones.findByExpedienteId(expedienteId).map(p -> {
            Map<String, Object> a = new HashMap<>();
            a.put("tipoPlaza", List.copyOf(p.tipos()));
            a.put("discapacidad", p.isDiscapacidad());
            a.put("licenciadoFfaa", p.isLicenciadoFfaa());
            a.put("especialidad", p.getEspecialidad());
            a.put("nivel", p.getNivel());
            return a;
        }).orElseGet(Map::of);
    }

    /** Mantiene la copia del estado del expediente en la postulación (misma transacción). */
    @EventListener
    void alTransitar(EventosTramite.TransicionEjecutada evento) {
        if (Nombramiento.TIPO.equals(evento.tipoTramite())) {
            postulaciones.findByExpedienteId(evento.expedienteId())
                    .ifPresent(p -> p.actualizarEstadoExpediente(evento.estadoDestino()));
        }
    }
}
