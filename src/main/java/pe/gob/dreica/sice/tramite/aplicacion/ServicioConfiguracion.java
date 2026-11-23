package pe.gob.dreica.sice.tramite.aplicacion;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.json.JsonCanonico;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.identidad.CatalogoPermisos;
import pe.gob.dreica.sice.organizacion.DirectorioUnidades;
import pe.gob.dreica.sice.tramite.EventosTramite;
import pe.gob.dreica.sice.tramite.dominio.DefinicionFlujo;
import pe.gob.dreica.sice.tramite.dominio.Estado;
import pe.gob.dreica.sice.tramite.dominio.Hito;
import pe.gob.dreica.sice.tramite.dominio.PlazoSla;
import pe.gob.dreica.sice.tramite.dominio.RepositorioTiposTramite;
import pe.gob.dreica.sice.tramite.dominio.RequisitoDocumental;
import pe.gob.dreica.sice.tramite.dominio.TipoTramite;
import pe.gob.dreica.sice.tramite.dominio.Transicion;
import pe.gob.dreica.sice.tramite.dominio.ValidadorFlujo;

/**
 * Registro de tipos de trámite. Registrar un código existente crea una versión nueva y desactiva la
 * anterior; los expedientes ya iniciados siguen con la versión con la que nacieron.
 */
@Service
public class ServicioConfiguracion {

    private final RepositorioTiposTramite tipos;
    private final DirectorioUnidades unidades;
    private final CatalogoPermisos permisos;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;

    public ServicioConfiguracion(RepositorioTiposTramite tipos, DirectorioUnidades unidades,
            CatalogoPermisos permisos, ApplicationEventPublisher eventos, Clock reloj) {
        this.tipos = tipos;
        this.unidades = unidades;
        this.permisos = permisos;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    public List<String> validar(DefinicionFlujo d) {
        List<String> errores = new ArrayList<>(ValidadorFlujo.validar(d));
        if (d.unidadInicialCodigo() != null && unidades.porCodigo(d.unidadInicialCodigo()).isEmpty()) {
            errores.add("La unidad inicial " + d.unidadInicialCodigo() + " no existe.");
        }
        if (d.transiciones() != null) {
            Set<String> faltantes = permisos.inexistentes(d.transiciones().stream()
                    .map(DefinicionFlujo.TransicionDef::permiso).filter(Objects::nonNull).toList());
            faltantes.forEach(p -> errores.add("El permiso " + p + " no existe."));
        }
        return errores;
    }

    @Transactional
    public TipoTramite registrar(DefinicionFlujo d) {
        List<String> errores = validar(d);
        if (!errores.isEmpty()) {
            throw new ReglaNegocioException("flujo-invalido", String.join(" ", errores));
        }
        tipos.findFirstByCodigoAndActivoTrue(d.codigo()).ifPresent(TipoTramite::desactivar);
        UUID unidadInicial = d.unidadInicialCodigo() == null ? null
                : unidades.porCodigo(d.unidadInicialCodigo()).orElseThrow().id();
        var tipo = new TipoTramite(d.codigo(), tipos.ultimaVersion(d.codigo()) + 1, d.nombre(), d.sigla(),
                d.descripcion(), unidadInicial, d.permiteInicioCiudadano(), reloj.instant());

        Map<String, Estado> estados = new HashMap<>();
        int orden = 0;
        for (var e : d.estados()) {
            var estado = new Estado(tipo, e.codigo(), e.nombre(), e.inicial(), e.esFinal(), e.publico(),
                    e.atiendeSolicitante(), orden++,
                    new PlazoSla(e.plazoCantidad(), e.plazoUnidad(), e.alertaPrevia()));
            estados.put(e.codigo(), estado);
            tipo.getEstados().add(estado);
        }
        Map<String, Hito> hitos = new HashMap<>();
        if (d.hitos() != null) {
            int ordenHito = 1;
            for (var h : d.hitos()) {
                var hito = new Hito(tipo, h.codigo(), h.nombre(), ordenHito++);
                hitos.put(h.codigo(), hito);
                tipo.getHitos().add(hito);
            }
        }
        orden = 0;
        for (var t : d.transiciones()) {
            tipo.getTransiciones().add(new Transicion(tipo, estados.get(t.origen()), estados.get(t.destino()),
                    t.accion(), t.nombre(), t.permiso(), t.soloSolicitante(), t.requiereChecklistCompleto(),
                    t.requiereComentario(), t.emiteCargo(), t.hito() == null ? null : hitos.get(t.hito()), orden++));
        }
        orden = 0;
        if (d.requisitos() != null) {
            for (var r : d.requisitos()) {
                String condicion = r.condicion() == null || r.condicion().isEmpty() ? null : JsonCanonico.escribir(r.condicion());
                tipo.getRequisitos().add(new RequisitoDocumental(tipo, r.codigo(), r.nombre(), r.descripcion(),
                        r.obligatorio(), condicion, orden++, r.servicioVerificacion()));
            }
        }
        tipos.save(tipo);
        eventos.publishEvent(new EventosTramite.TipoTramiteRegistrado(tipo.getId(), tipo.getCodigo(),
                tipo.getVersion(), ContextoSeguridad.idActualONulo()));
        return tipo;
    }

    @Transactional(readOnly = true)
    public List<TipoTramite> listar() {
        return tipos.findAllByOrderByCodigoAscVersionDesc();
    }

    @Transactional(readOnly = true)
    public List<TipoTramite> activos() {
        return tipos.findByActivoTrueOrderByNombre();
    }

    @Transactional(readOnly = true)
    public TipoTramite obtener(UUID id) {
        TipoTramite tipo = tipos.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Tipo de trámite", id));
        // Inicializa las colecciones dentro de la transacción para el mapeo a DTO.
        tipo.getEstados().size();
        tipo.getTransiciones().forEach(t -> t.getOrigen().getCodigo());
        tipo.getRequisitos().size();
        tipo.getHitos().size();
        return tipo;
    }
}
