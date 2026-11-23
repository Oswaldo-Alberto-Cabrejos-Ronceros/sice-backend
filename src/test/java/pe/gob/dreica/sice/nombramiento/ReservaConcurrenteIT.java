package pe.gob.dreica.sice.nombramiento;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.integracion.Coordenada;
import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioAdjudicacion;
import pe.gob.dreica.sice.nombramiento.dominio.Convocatoria;
import pe.gob.dreica.sice.nombramiento.dominio.InstitucionEducativa;
import pe.gob.dreica.sice.nombramiento.dominio.Plaza;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioConvocatorias;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioInstituciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPlazas;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPostulaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioTurnos;
import pe.gob.dreica.sice.nombramiento.dominio.TurnoAdjudicacion;
import pe.gob.dreica.sice.organizacion.UnidadPlazo;
import pe.gob.dreica.sice.soporte.PruebaIntegracion;
import pe.gob.dreica.sice.tramite.MotorTramites;

/**
 * C-03: varios docentes con turno en curso intentan reservar la MISMA plaza en el mismo instante.
 * Exactamente uno debe lograrlo; el resto recibe "plaza tomada" o "recurso ocupado". Se repite para descartar
 * que pase por azar del planificador de hilos.
 */
@PruebaIntegracion
class ReservaConcurrenteIT {

    private static final int DOCENTES = 12;

    @Autowired ServicioAdjudicacion adjudicacion;
    @Autowired RepositorioConvocatorias convocatorias;
    @Autowired RepositorioInstituciones instituciones;
    @Autowired RepositorioPlazas plazas;
    @Autowired RepositorioPostulaciones postulaciones;
    @Autowired RepositorioTurnos turnos;
    @Autowired MotorTramites motor;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcClient jdbc;

    private final List<Postulacion> docentes = new ArrayList<>();
    private UUID convocatoriaId;
    private InstitucionEducativa ie;

    @BeforeEach
    void preparar() {
        docentes.clear();
        tx.executeWithoutResult(s -> {
            var parametros = new Convocatoria.Parametros(new BigDecimal("60"), new BigDecimal("0.7"), new BigDecimal("0.3"),
                    new BigDecimal("15"), new BigDecimal("10"), List.of("Sede"), Instant.now(), 0, UnidadPlazo.HORAS, 30, 120,
                    DOCENTES, 0, 10_000, null);
            var c = new Convocatoria("CONC-" + System.nanoTime() % 1_000_000, "Concurrencia", 2026, parametros, Instant.now());
            c.avanzarA(Convocatoria.Fase.EXAMEN);
            c.avanzarA(Convocatoria.Fase.EVALUACION);
            c.abrirReclamos(Instant.now());
            c.avanzarA(Convocatoria.Fase.ADJUDICACION);
            c.marcarInicioAdjudicacion(Instant.now());
            convocatoriaId = convocatorias.save(c).getId();
            ie = instituciones.findByCodigoModular("0300001").orElseThrow();
        });
        UUID ugel = ie.getUgelId();
        for (int i = 0; i < DOCENTES; i++) {
            String dni = "400000%02d".formatted(16 + i);
            UUID usuario = jdbc.sql("select id from usuario where dni = ?").param(dni).query(UUID.class).single();
            Postulacion p = tx.execute(s -> {
                var postulacion = new Postulacion(convocatoriaId, usuario,
                        new Postulacion.DatosPersonales(dni, "N", "A", LocalDate.of(1990, 1, 1), "ICA", new Coordenada(-14.06, -75.72)),
                        new Postulacion.DatosPostulacion("9" + dni, dni + "@x.pe", "IESPP", 2015, "EDUCACION PRIMARIA", "PRIMARIA",
                                "EBR", ugel, Set.of(), false, false), Instant.now());
                var exp = motor.crear("NOMBRAMIENTO_DOCENTE", "Prueba de concurrencia", usuario, Map.of());
                postulacion.vincularExpediente(exp.id(), exp.codigo(), "APTO_ADJUDICACION");
                postulaciones.save(postulacion);
                var turno = new TurnoAdjudicacion(convocatoriaId, postulacion.getId(), docentes.size() + 1, Instant.now());
                turno.iniciar(Instant.now(), Duration.ofMinutes(30));
                turnos.save(turno);
                return postulacion;
            });
            docentes.add(p);
        }
    }

    @RepeatedTest(5)
    void soloUnDocenteObtieneLaPlaza() throws Exception {
        UUID plazaId = tx.execute(s -> plazas.save(new Plaza(convocatoriaId, "C" + System.nanoTime() % 1_000_000, ie,
                "PRIMARIA", "EBR", "EDUCACION PRIMARIA", Set.of(), null)).getId());

        var exitos = new AtomicInteger();
        var rechazos = new ConcurrentLinkedQueue<Class<?>>();
        var listos = new CountDownLatch(DOCENTES);
        var largada = new CountDownLatch(1);
        try (ExecutorService hilos = Executors.newFixedThreadPool(DOCENTES)) {
            for (Postulacion p : docentes) {
                hilos.submit(() -> {
                    var actor = new UsuarioActual(p.getUsuarioId(), p.getDni(), "Docente", Set.of("POSTULANTE"), Set.of("NOMBRAMIENTO_POSTULAR"));
                    listos.countDown();
                    try {
                        largada.await();
                        adjudicacion.reservar(p.getId(), plazaId, actor);
                        exitos.incrementAndGet();
                    } catch (ConflictoException | PessimisticLockingFailureException e) {
                        rechazos.add(e.getClass());
                    } catch (Exception e) {
                        rechazos.add(e.getClass());
                    }
                    return null;
                });
            }
            listos.await(10, TimeUnit.SECONDS);
            largada.countDown();
            hilos.shutdown();
            assertThat(hilos.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        }

        assertThat(exitos.get()).isEqualTo(1);
        assertThat(rechazos).hasSize(DOCENTES - 1)
                .allMatch(c -> ConflictoException.class.isAssignableFrom(c) || PessimisticLockingFailureException.class.isAssignableFrom(c));
        assertThat(plazas.findById(plazaId).orElseThrow().getEstado()).isEqualTo(Plaza.Estado.RESERVADA);
        long activas = jdbc.sql("select count(*) from reserva_plaza where plaza_id = ? and estado = 'ACTIVA'")
                .param(plazaId).query(Long.class).single();
        assertThat(activas).isEqualTo(1);

        // Libera la reserva para la siguiente repetición (cada repetición usa una plaza nueva).
        jdbc.sql("update reserva_plaza set estado = 'LIBERADA' where plaza_id = ?").param(plazaId).update();
    }
}
