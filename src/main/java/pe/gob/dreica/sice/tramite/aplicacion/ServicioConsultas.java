package pe.gob.dreica.sice.tramite.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.identidad.DirectorioUsuarios;
import pe.gob.dreica.sice.organizacion.DirectorioUnidades;
import pe.gob.dreica.sice.tramite.dominio.Estado;
import pe.gob.dreica.sice.tramite.dominio.Expediente;
import pe.gob.dreica.sice.tramite.dominio.RepositorioCargos;
import pe.gob.dreica.sice.tramite.dominio.RepositorioDerivaciones;
import pe.gob.dreica.sice.tramite.dominio.RepositorioExpedientes;
import pe.gob.dreica.sice.tramite.dominio.RepositorioMovimientos;

/** Consultas de lectura: bandejas, línea de tiempo y consulta pública. */
@Service
@Transactional(readOnly = true)
public class ServicioConsultas {

    private final RepositorioExpedientes expedientes;
    private final RepositorioMovimientos movimientos;
    private final RepositorioDerivaciones derivaciones;
    private final RepositorioCargos cargos;
    private final GestorDocumentos documentos;
    private final DirectorioUsuarios usuarios;
    private final DirectorioUnidades unidades;
    private final Clock reloj;

    public ServicioConsultas(RepositorioExpedientes expedientes, RepositorioMovimientos movimientos,
            RepositorioDerivaciones derivaciones, RepositorioCargos cargos, GestorDocumentos documentos,
            DirectorioUsuarios usuarios, DirectorioUnidades unidades, Clock reloj) {
        this.expedientes = expedientes;
        this.movimientos = movimientos;
        this.derivaciones = derivaciones;
        this.cargos = cargos;
        this.documentos = documentos;
        this.usuarios = usuarios;
        this.unidades = unidades;
        this.reloj = reloj;
    }

    public enum Vista { BANDEJA, MIS_SOLICITUDES, TODOS }

    public Page<Expediente> buscar(UsuarioActual actor, Vista vista, String texto, String estado, Boolean vencidos,
            Pageable pagina) {
        Specification<Expediente> filtro = switch (vista) {
            case MIS_SOLICITUDES -> (r, q, cb) -> cb.equal(r.get("solicitanteId"), actor.id());
            case BANDEJA -> {
                UUID unidad = usuarios.porId(actor.id()).map(DirectorioUsuarios.ResumenUsuario::unidadOrganicaId).orElse(null);
                yield (r, q, cb) -> cb.and(
                        cb.isNull(r.get("cerradoEn")),
                        cb.isFalse(r.get("estado").<Boolean>get("atiendeSolicitante")),
                        unidad == null
                                ? cb.equal(r.get("responsableActualId"), actor.id())
                                : cb.or(cb.equal(r.get("responsableActualId"), actor.id()),
                                        cb.and(cb.isNull(r.get("responsableActualId")),
                                                cb.equal(r.get("unidadActualId"), unidad))));
            }
            case TODOS -> {
                if (!actor.tienePermiso(Permisos.EXPEDIENTE_VER_TODOS)) {
                    throw new ReglaNegocioException("vista-no-permitida", "No tiene acceso a todos los expedientes.");
                }
                yield (r, q, cb) -> cb.conjunction();
            }
        };
        if (texto != null && !texto.isBlank()) {
            String patron = "%" + texto.trim().toLowerCase() + "%";
            filtro = filtro.and((r, q, cb) -> cb.or(cb.like(cb.lower(r.<String>get("codigo")), patron),
                    cb.like(cb.lower(r.<String>get("asunto")), patron)));
        }
        if (estado != null && !estado.isBlank()) {
            filtro = filtro.and((r, q, cb) -> cb.equal(r.get("estado").get("codigo"), estado));
        }
        if (Boolean.TRUE.equals(vencidos)) {
            Instant ahora = reloj.instant();
            filtro = filtro.and((r, q, cb) -> cb.lessThan(r.<Instant>get("venceEn"), ahora));
        }
        return expedientes.findAll(filtro, pagina);
    }

    public List<EntradaLineaTiempo> lineaTiempo(Expediente e) {
        List<EntradaLineaTiempo> entradas = new ArrayList<>();
        Map<String, String> nombresEstado = new java.util.HashMap<>();
        e.getTipoTramite().getEstados().forEach(s -> nombresEstado.put(s.getCodigo(), s.getNombre()));

        var movs = movimientos.findByExpedienteIdOrderByOcurridoEnAsc(e.getId());
        var ders = derivaciones.findByExpedienteIdOrderByDerivadoEnAsc(e.getId());
        var docs = documentos.listar(e.getId());
        var cars = cargos.findByExpedienteIdOrderByEmitidoEnAsc(e.getId());

        Set<UUID> actores = new HashSet<>();
        movs.forEach(m -> agregar(actores, m.getActorId()));
        ders.forEach(d -> { agregar(actores, d.getDeUsuarioId()); agregar(actores, d.getRecibidoPor()); });
        docs.forEach(d -> d.versiones().forEach(v -> agregar(actores, v.cargadoPor())));
        Map<UUID, DirectorioUsuarios.ResumenUsuario> nombres = usuarios.porIds(actores);

        for (var m : movs) {
            String titulo = m.getEstadoOrigen() == null
                    ? "Expediente registrado en " + nombresEstado.get(m.getEstadoDestino())
                    : nombresEstado.get(m.getEstadoOrigen()) + " → " + nombresEstado.get(m.getEstadoDestino());
            entradas.add(new EntradaLineaTiempo("MOVIMIENTO", m.getOcurridoEn(), titulo, m.getComentario(),
                    nombre(nombres, m.getActorId()), m.getHito(), m.getSegundosEnEstadoAnterior()));
        }
        for (var d : ders) {
            entradas.add(new EntradaLineaTiempo("DERIVACION", d.getDerivadoEn(),
                    "Derivado a " + nombreUnidad(d.getAUnidadId()), d.getMotivo(),
                    nombre(nombres, d.getDeUsuarioId()), null, null));
            if (d.getRecibidoEn() != null) {
                entradas.add(new EntradaLineaTiempo("RECEPCION", d.getRecibidoEn(),
                        "Recibido en " + nombreUnidad(d.getAUnidadId()), null,
                        nombre(nombres, d.getRecibidoPor()), null, null));
            }
        }
        for (var d : docs) {
            if (d.generado()) {
                continue;
            }
            for (var v : d.versiones()) {
                entradas.add(new EntradaLineaTiempo("DOCUMENTO", v.cargadoEn(),
                        "Documento " + d.requisitoCodigo() + " (versión " + v.numero() + ")",
                        v.nombreArchivo() + " · SHA-256 " + v.sha256(), nombre(nombres, v.cargadoPor()), null, null));
            }
        }
        for (var c : cars) {
            entradas.add(new EntradaLineaTiempo("CARGO", c.getEmitidoEn(), "Cargo electrónico " + c.getNumeroRegistro(),
                    c.getMotivo(), null, null, null));
        }
        entradas.sort(Comparator.comparing(EntradaLineaTiempo::fecha));
        return entradas;
    }

    /** Solo información no personal: estados públicos, fechas y unidad donde se encuentra. */
    public ConsultaPublica consultaPublica(String codigo) {
        Expediente e = expedientes.findByCodigo(codigo.trim().toUpperCase())
                .orElseThrow(() -> new RecursoNoEncontradoException("Expediente", codigo));
        Map<String, Estado> estados = new java.util.HashMap<>();
        e.getTipoTramite().getEstados().forEach(s -> estados.put(s.getCodigo(), s));
        List<HitoPublico> historial = movimientos.findByExpedienteIdOrderByOcurridoEnAsc(e.getId()).stream()
                .filter(m -> estados.get(m.getEstadoDestino()).isPublico())
                .map(m -> new HitoPublico(estados.get(m.getEstadoDestino()).getNombre(), m.getOcurridoEn()))
                .toList();
        Instant ultima = movimientos.findByExpedienteIdOrderByOcurridoEnAsc(e.getId()).stream()
                .map(m -> m.getOcurridoEn()).max(Comparator.naturalOrder()).orElse(e.getAbiertoEn());
        return new ConsultaPublica(e.getCodigo(), e.getTipoTramite().getNombre(),
                e.getEstado().isPublico() ? e.getEstado().getNombre() : "En trámite",
                e.cerrado(), nombreUnidad(e.getUnidadActualId()), e.getAbiertoEn(), ultima, e.getVenceEn(),
                e.vencido(reloj.instant()), historial);
    }

    public Optional<DerivacionPendiente> derivacionPendiente(UUID expedienteId) {
        return derivaciones.findFirstByExpedienteIdAndRecibidoEnIsNull(expedienteId)
                .map(d -> new DerivacionPendiente(d.getId(), nombreUnidad(d.getAUnidadId()), d.getAUnidadId(),
                        d.getAUsuarioId(), d.getMotivo(), d.getDerivadoEn()));
    }

    public String nombreUnidad(UUID id) {
        return id == null ? "-" : unidades.porId(id).map(DirectorioUnidades.UnidadResumen::nombre).orElse("-");
    }

    private static void agregar(Set<UUID> ids, UUID id) {
        if (id != null) {
            ids.add(id);
        }
    }

    private static String nombre(Map<UUID, DirectorioUsuarios.ResumenUsuario> nombres, UUID id) {
        if (id == null) {
            return "Sistema";
        }
        var r = nombres.get(id);
        return r == null ? "-" : r.nombreCompleto();
    }

    public record EntradaLineaTiempo(String tipo, Instant fecha, String titulo, String detalle, String actor,
            String hito, Long segundosEnEstadoAnterior) {
    }

    public record ConsultaPublica(String codigo, String tipoTramite, String estado, boolean concluido,
            String ubicacionActual, Instant fechaInicio, Instant ultimaActualizacion, Instant venceEn,
            boolean vencido, List<HitoPublico> historial) {
    }

    public record HitoPublico(String estado, Instant fecha) {
    }

    public record DerivacionPendiente(UUID id, String unidadDestino, UUID unidadDestinoId, UUID usuarioDestinoId,
            String motivo, Instant derivadoEn) {
    }
}
