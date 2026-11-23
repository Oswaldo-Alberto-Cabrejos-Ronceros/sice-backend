package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.nombramiento.EventosNombramiento.VerificacionSolicitada;
import pe.gob.dreica.sice.nombramiento.dominio.Alerta;
import pe.gob.dreica.sice.nombramiento.dominio.Convocatoria;
import pe.gob.dreica.sice.nombramiento.dominio.ObservacionDocumento;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioAlertas;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioObservaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPostulaciones;
import pe.gob.dreica.sice.tramite.spi.ContextoTransicion;
import pe.gob.dreica.sice.tramite.spi.EfectoTransicion;
import pe.gob.dreica.sice.tramite.spi.GuardaCargaDocumento;
import pe.gob.dreica.sice.tramite.spi.GuardaTransicion;
import pe.gob.dreica.sice.tramite.spi.ResultadoGuarda;

/**
 * Guardas, efectos y regla de carga del nombramiento (puntos de extensión del motor). Se aplican también si la
 * acción se ejecuta desde la vista genérica del expediente, así ninguna pantalla puede saltarse las reglas.
 */
@Configuration(proxyBeanMethods = false)
class ReglasDelFlujo {

    record Guarda(String codigoAccion, Function<ContextoTransicion, ResultadoGuarda> regla) implements GuardaTransicion {
        public String codigoTipoTramite() { return Nombramiento.TIPO; }
        public ResultadoGuarda evaluar(ContextoTransicion c) { return regla.apply(c); }
    }

    record Efecto(String codigoAccion, Consumer<ContextoTransicion> accion) implements EfectoTransicion {
        public String codigoTipoTramite() { return Nombramiento.TIPO; }
        public void aplicar(ContextoTransicion c) { accion.accept(c); }
    }

    private final RepositorioPostulaciones postulaciones;
    private final RepositorioObservaciones observaciones;
    private final RepositorioAlertas alertas;
    private final GestorDocumentos documentos;
    private final Soporte soporte;

    ReglasDelFlujo(RepositorioPostulaciones postulaciones, RepositorioObservaciones observaciones,
            RepositorioAlertas alertas, GestorDocumentos documentos, Soporte soporte) {
        this.postulaciones = postulaciones;
        this.observaciones = observaciones;
        this.alertas = alertas;
        this.documentos = documentos;
        this.soporte = soporte;
    }

    private Postulacion postulacion(ContextoTransicion c) {
        return postulaciones.findByExpedienteId(c.expedienteId()).orElseThrow();
    }

    // ------------------------------------------------------------------ guardas

    @Bean
    GuardaTransicion guardaInscribir() {
        return new Guarda(Nombramiento.Accion.INSCRIBIR, c -> fase(postulacion(c), Convocatoria.Fase.INSCRIPCION,
                "Las inscripciones de la convocatoria están cerradas."));
    }

    @Bean
    GuardaTransicion guardaPresentar() {
        return new Guarda(Nombramiento.Accion.PRESENTAR_EXPEDIENTE, c -> fase(postulacion(c), Convocatoria.Fase.EVALUACION,
                "El plazo de presentación de expedientes no está abierto."));
    }

    @Bean
    GuardaTransicion guardaObservar() {
        return new Guarda(Nombramiento.Accion.OBSERVAR, c -> observaciones
                .findByPostulacionIdAndEstado(postulacion(c).getId(), ObservacionDocumento.Estado.BORRADOR).isEmpty()
                        ? ResultadoGuarda.bloquear("Registre al menos una observación por documento en la pantalla de verificación.")
                        : ResultadoGuarda.permitir());
    }

    @Bean
    GuardaTransicion guardaSubsanar() {
        return new Guarda(Nombramiento.Accion.SUBSANAR, c -> {
            var pendientes = pendientesDeSubsanar(postulacion(c));
            return pendientes.isEmpty() ? ResultadoGuarda.permitir()
                    : ResultadoGuarda.bloquear("Falta cargar una nueva versión de: " + String.join(", ", pendientes) + ".");
        });
    }

    @Bean
    GuardaTransicion guardaConforme() {
        return new Guarda(Nombramiento.Accion.DECLARAR_CONFORME, c -> {
            Postulacion p = postulacion(c);
            if (p.getVerificacionEstado() != Postulacion.EstadoVerificacion.COMPLETA) {
                return ResultadoGuarda.bloquear("La verificación con la PIDE aún no termina.");
            }
            long pendientes = alertas.countByPostulacionIdAndEstado(p.getId(), Alerta.Estado.PENDIENTE);
            if (pendientes > 0) {
                return ResultadoGuarda.bloquear("Revise las " + pendientes + " alerta(s) pendiente(s) antes de decidir.");
            }
            if (p.getPuntajeExpediente() == null) {
                return ResultadoGuarda.bloquear("Registre el puntaje del expediente en la pantalla de verificación.");
            }
            return ResultadoGuarda.permitir();
        });
    }

    private ResultadoGuarda fase(Postulacion p, Convocatoria.Fase fase, String mensaje) {
        return soporte.convocatoria(p.getConvocatoriaId()).getFase() == fase ? ResultadoGuarda.permitir()
                : ResultadoGuarda.bloquear(mensaje);
    }

    /** Requisitos observados que aún no tienen una versión cargada después de la notificación. */
    List<String> pendientesDeSubsanar(Postulacion p) {
        Map<String, Instant> ultimaCarga = new LinkedHashMap<>();
        documentos.listar(p.getExpedienteId()).stream().filter(d -> !d.generado() && !d.versiones().isEmpty())
                .forEach(d -> ultimaCarga.put(d.requisitoCodigo(), d.versiones().getFirst().cargadoEn()));
        var faltan = new ArrayList<String>();
        for (ObservacionDocumento o : observaciones.findByPostulacionIdAndEstado(p.getId(), ObservacionDocumento.Estado.ABIERTA)) {
            Instant carga = ultimaCarga.get(o.getRequisitoCodigo());
            if (carga == null || !carga.isAfter(o.getNotificadaEn())) {
                faltan.add(o.getRequisitoCodigo());
            }
        }
        return faltan;
    }

    // ------------------------------------------------------------------ efectos

    /** E3: el evento de la bitácora guarda el hash de cada documento presentado; luego se verifica con la PIDE. */
    @Bean
    EfectoTransicion efectoPresentar() {
        return new Efecto(Nombramiento.Accion.PRESENTAR_EXPEDIENTE, c -> {
            Postulacion p = postulacion(c);
            Map<String, Object> hashes = hashesVigentes(p.getExpedienteId());
            c.datosAuditoria().put("documentos", hashes);
            p.verificacion(Postulacion.EstadoVerificacion.PENDIENTE, soporte.ahora());
            soporte.publicar(new VerificacionSolicitada(p.getId(), List.copyOf(hashes.keySet())));
        });
    }

    @Bean
    EfectoTransicion efectoSubsanar() {
        return new Efecto(Nombramiento.Accion.SUBSANAR, c -> {
            Postulacion p = postulacion(c);
            var subsanados = new ArrayList<String>();
            for (ObservacionDocumento o : observaciones.findByPostulacionIdAndEstado(p.getId(), ObservacionDocumento.Estado.ABIERTA)) {
                o.subsanar(soporte.ahora());
                subsanados.add(o.getRequisitoCodigo());
            }
            Map<String, Object> hashes = hashesVigentes(p.getExpedienteId());
            hashes.keySet().retainAll(subsanados);
            c.datosAuditoria().put("subsanados", hashes);
            p.verificacion(Postulacion.EstadoVerificacion.PENDIENTE, soporte.ahora());
            soporte.publicar(new VerificacionSolicitada(p.getId(), subsanados));
        });
    }

    private Map<String, Object> hashesVigentes(UUID expedienteId) {
        Map<String, Object> hashes = new LinkedHashMap<>();
        documentos.listar(expedienteId).stream().filter(d -> !d.generado() && !d.versiones().isEmpty())
                .forEach(d -> hashes.put(d.requisitoCodigo(), d.versiones().getFirst().sha256()));
        return hashes;
    }

    // ---------------------------------------------------------- regla de carga

    @Bean
    GuardaCargaDocumento reglaCarga() {
        return new GuardaCargaDocumento() {
            @Override
            public String codigoTipoTramite() {
                return Nombramiento.TIPO;
            }

            @Override
            public ResultadoGuarda evaluar(UUID expedienteId, String estado, String requisito,
                    pe.gob.dreica.sice.compartido.seguridad.UsuarioActual actor) {
                if (Nombramiento.Requisito.FIRMADOS_EN_LINEA.contains(requisito)) {
                    return ResultadoGuarda.bloquear("El FUT y las declaraciones juradas se generan y firman en línea desde «Mi postulación».");
                }
                if (Nombramiento.Estado.EXPEDIENTE_HABILITADO.equals(estado)) {
                    return ResultadoGuarda.permitir();
                }
                if (Nombramiento.Estado.OBSERVADO.equals(estado)) {
                    Postulacion p = postulaciones.findByExpedienteId(expedienteId).orElseThrow();
                    boolean observado = observaciones.findByPostulacionIdAndEstado(p.getId(), ObservacionDocumento.Estado.ABIERTA)
                            .stream().anyMatch(o -> o.getRequisitoCodigo().equals(requisito));
                    return observado ? ResultadoGuarda.permitir()
                            : ResultadoGuarda.bloquear("Durante la subsanación solo puede cargar los documentos observados.");
                }
                return ResultadoGuarda.bloquear("En esta etapa del concurso no se pueden cargar documentos.");
            }
        };
    }
}
