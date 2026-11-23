package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.config.ConfigReloj;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.integracion.ServicioAntecedentes;
import pe.gob.dreica.sice.integracion.ServicioGradosTitulos;
import pe.gob.dreica.sice.integracion.ServicioReniec;
import pe.gob.dreica.sice.integracion.ServicioSalud;
import pe.gob.dreica.sice.nombramiento.EventosNombramiento.VerificacionSolicitada;
import pe.gob.dreica.sice.nombramiento.dominio.Alerta;
import pe.gob.dreica.sice.nombramiento.dominio.MotorAlertas;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;
import pe.gob.dreica.sice.nombramiento.dominio.ReglasVerificacion;
import pe.gob.dreica.sice.nombramiento.dominio.ReglasVerificacion.Resultado;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioAlertas;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPostulaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioVerificaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioVinculos;
import pe.gob.dreica.sice.nombramiento.dominio.VerificacionDocumento;
import pe.gob.dreica.sice.nombramiento.dominio.VerificacionDocumento.Semaforo;

/**
 * N-06 y N-07: consulta en paralelo a RENIEC, SUNEDU/MINEDU, PNP/PJ y MINSA, consolida un semáforo por documento y
 * ejecuta el motor de alertas. Corre de forma asíncrona tras confirmar la presentación (el evento queda registrado
 * en la tabla event_publication y se reintenta si el servidor se reinicia).
 */
@Service
public class ServicioVerificacion {

    private static final Logger log = LoggerFactory.getLogger(ServicioVerificacion.class);
    private static final Map<String, String> SERVICIO = Map.of(
            Nombramiento.Requisito.DNI, "RENIEC", Nombramiento.Requisito.PARTIDA_NACIMIENTO, "RENIEC",
            Nombramiento.Requisito.TITULO, "SUNEDU", Nombramiento.Requisito.CERTIFICADO_ESTUDIOS, "MINEDU",
            Nombramiento.Requisito.SEGUNDA_ESPECIALIDAD, "MINEDU", Nombramiento.Requisito.ANTECEDENTES_PENALES, "PNP_PJ",
            Nombramiento.Requisito.CERTIFICADO_SALUD, "MINSA");

    private final RepositorioPostulaciones postulaciones;
    private final RepositorioVerificaciones verificaciones;
    private final RepositorioAlertas alertas;
    private final RepositorioVinculos vinculos;
    private final GestorDocumentos documentos;
    private final ServicioReniec reniec;
    private final ServicioGradosTitulos grados;
    private final ServicioAntecedentes antecedentes;
    private final ServicioSalud salud;
    private final Soporte soporte;
    private final Duration tiempoMaximo;

    public ServicioVerificacion(RepositorioPostulaciones postulaciones, RepositorioVerificaciones verificaciones,
            RepositorioAlertas alertas, RepositorioVinculos vinculos, GestorDocumentos documentos, ServicioReniec reniec,
            ServicioGradosTitulos grados, ServicioAntecedentes antecedentes, ServicioSalud salud, Soporte soporte,
            @Value("${sice.integracion.tiempo-maximo:3s}") Duration tiempoMaximo) {
        this.postulaciones = postulaciones;
        this.verificaciones = verificaciones;
        this.alertas = alertas;
        this.vinculos = vinculos;
        this.documentos = documentos;
        this.reniec = reniec;
        this.grados = grados;
        this.antecedentes = antecedentes;
        this.salud = salud;
        this.soporte = soporte;
        this.tiempoMaximo = tiempoMaximo;
    }

    @ApplicationModuleListener
    void alSolicitar(VerificacionSolicitada evento) {
        verificar(evento.postulacionId(), evento.requisitos());
    }

    @Transactional
    public void verificar(UUID postulacionId, Collection<String> requisitos) {
        Postulacion p = soporte.postulacion(postulacionId);
        p.verificacion(Postulacion.EstadoVerificacion.EN_CURSO, soporte.ahora());
        Map<String, UUID> versiones = new HashMap<>();
        documentos.listar(p.getExpedienteId()).stream().filter(d -> !d.generado() && !d.versiones().isEmpty())
                .forEach(d -> versiones.put(d.requisitoCodigo(), d.versiones().getFirst().versionId()));

        // Consultas en paralelo con hilos virtuales; cada una con tiempo máximo. Un servicio caído no bloquea al resto.
        String dni = p.getDni();
        try (ExecutorService hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            var fReniec = consultar(hilos, () -> reniec.consultar(dni));
            var fGrados = consultar(hilos, () -> grados.consultar(dni));
            var fAntecedentes = consultar(hilos, () -> antecedentes.consultar(dni));
            var fSalud = consultar(hilos, () -> salud.consultar(dni));
            LocalDate hoy = LocalDate.now(ConfigReloj.ZONA_LIMA);

            Map<String, Object> resumen = new LinkedHashMap<>();
            for (String requisito : requisitos) {
                UUID version = versiones.get(requisito);
                if (version == null) {
                    continue;
                }
                Resultado r = switch (requisito) {
                    case Nombramiento.Requisito.DNI -> conServicio(fReniec, x -> ReglasVerificacion.dni(p, x));
                    case Nombramiento.Requisito.PARTIDA_NACIMIENTO -> conServicio(fReniec, ReglasVerificacion::partidaNacimiento);
                    case Nombramiento.Requisito.TITULO -> conServicio(fGrados, x -> ReglasVerificacion.titulo(p, x));
                    case Nombramiento.Requisito.CERTIFICADO_ESTUDIOS -> conServicio(fGrados, ReglasVerificacion::certificadoEstudios);
                    case Nombramiento.Requisito.SEGUNDA_ESPECIALIDAD -> conServicio(fGrados, ReglasVerificacion::segundaEspecialidad);
                    case Nombramiento.Requisito.ANTECEDENTES_PENALES -> conServicio(fAntecedentes, ReglasVerificacion::antecedentes);
                    case Nombramiento.Requisito.CERTIFICADO_SALUD -> conServicio(fSalud, x -> ReglasVerificacion.salud(x, hoy));
                    case Nombramiento.Requisito.FUT, Nombramiento.Requisito.DECLARACIONES_JURADAS ->
                            new Resultado(Semaforo.VERDE, "Generado y firmado electrónicamente en el sistema.");
                    default -> new Resultado(Semaforo.GRIS, "Sin servicio de verificación: revisión manual del Comité.");
                };
                verificaciones.save(new VerificacionDocumento(p.getId(), requisito, version,
                        SERVICIO.getOrDefault(requisito, "MANUAL"), r.semaforo(), r.detalle(), soporte.ahora()));
                resumen.put(requisito, r.semaforo().name());
            }
            p.verificacion(Postulacion.EstadoVerificacion.COMPLETA, soporte.ahora());
            int nuevas = ejecutarMotorAlertas(p);
            resumen.put("alertasNuevas", nuevas);
            soporte.auditar("VERIFICACION_PIDE", "POSTULACION", p.getCodigoExpediente(), p.getExpedienteId(), resumen);
        }
    }

    /** Semáforo vigente por requisito: el último resultado registrado. */
    @Transactional(readOnly = true)
    public Map<String, VerificacionDocumento> vigentes(UUID postulacionId) {
        Map<String, VerificacionDocumento> ultimo = new LinkedHashMap<>();
        for (VerificacionDocumento v : verificaciones.findByPostulacionIdOrderByVerificadoEnDesc(postulacionId)) {
            ultimo.putIfAbsent(v.getRequisitoCodigo(), v);
        }
        return ultimo;
    }

    private int ejecutarMotorAlertas(Postulacion p) {
        var entrada = new MotorAlertas.Entrada(p, new ArrayList<>(vigentes(p.getId()).values()),
                documentos.duplicados(p.getExpedienteId()),
                postulaciones.contarMismoContacto(p.getConvocatoriaId(), p.getId(), p.getCelular(), p.getCorreo()),
                vinculos.findAll());
        int nuevas = 0;
        for (MotorAlertas.Propuesta a : MotorAlertas.evaluar(entrada)) {
            boolean yaExiste = alertas.existsByPostulacionIdAndTipoAndRequisitoCodigoAndEstado(p.getId(), a.tipo(),
                    a.requisito(), Alerta.Estado.PENDIENTE);
            if (!yaExiste) {
                alertas.save(new Alerta(p.getId(), a.tipo(), a.severidad(), a.requisito(), a.detalle(), soporte.ahora()));
                nuevas++;
            }
        }
        return nuevas;
    }

    private <T> CompletableFuture<T> consultar(ExecutorService hilos, Supplier<T> llamada) {
        return CompletableFuture.supplyAsync(llamada, hilos).orTimeout(tiempoMaximo.toMillis(), TimeUnit.MILLISECONDS);
    }

    /** Si el servicio falla o excede el tiempo, el documento queda en gris para revisión manual (plan B del TO-BE). */
    private static <T> Resultado conServicio(CompletableFuture<T> futuro, java.util.function.Function<T, Resultado> regla) {
        try {
            return regla.apply(futuro.join());
        } catch (Exception e) {
            log.warn("Servicio externo no disponible: {}", e.getMessage());
            return new Resultado(Semaforo.GRIS, "Servicio no disponible: verificar manualmente con el PDF cargado.");
        }
    }

    static Optional<String> servicioDe(String requisito) {
        return Optional.ofNullable(SERVICIO.get(requisito));
    }
}
