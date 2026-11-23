package pe.gob.dreica.sice.nombramiento;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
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
 * C-03 (estrés): 50 docentes con turno en curso se lanzan a la vez sobre la MISMA plaza, 100 veces.
 * En cada ronda debe haber exactamente una reserva; un falso positivo (dos ganadores) o un error inesperado
 * hace fallar la prueba. Registra la latencia de cada intento en target/estres-reserva.txt.
 * <p>
 * Se ejecuta a pedido porque tarda minutos: {@code ./mvnw verify -Dsice.estres=true -Dit.test=EstresReservaIT}.
 */
@PruebaIntegracion
@EnabledIfSystemProperty(named = "sice.estres", matches = "true")
class EstresReservaIT {

    private static final int DOCENTES = 50;
    private static final int RONDAS = 100;

    @Autowired ServicioAdjudicacion adjudicacion;
    @Autowired RepositorioConvocatorias convocatorias;
    @Autowired RepositorioInstituciones instituciones;
    @Autowired RepositorioPlazas plazas;
    @Autowired RepositorioPostulaciones postulaciones;
    @Autowired RepositorioTurnos turnos;
    @Autowired MotorTramites motor;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcClient jdbc;

    @Test
    void cienRondasDeCincuentaDocentesSiempreUnSoloGanador() throws Exception {
        var preparacion = preparar();
        UUID convocatoriaId = preparacion.convocatoriaId();
        List<Postulacion> docentes = preparacion.docentes();
        InstitucionEducativa ie = instituciones.findByCodigoModular("0300001").orElseThrow();

        List<Long> latenciasMs = Collections.synchronizedList(new ArrayList<>());
        var inesperados = new ConcurrentLinkedQueue<String>();
        int conflictos = 0;
        long inicio = System.nanoTime();
        for (int ronda = 1; ronda <= RONDAS; ronda++) {
            UUID plazaId = tx.execute(s -> plazas.save(new Plaza(convocatoriaId, "E" + System.nanoTime() % 10_000_000, ie,
                    "PRIMARIA", "EBR", "EDUCACION PRIMARIA", Set.of(), null)).getId());
            var exitos = new AtomicInteger();
            var rechazos = new AtomicInteger();
            var listos = new CountDownLatch(DOCENTES);
            var largada = new CountDownLatch(1);
            try (ExecutorService hilos = Executors.newFixedThreadPool(DOCENTES)) {
                for (Postulacion p : docentes) {
                    hilos.submit(() -> {
                        var actor = new UsuarioActual(p.getUsuarioId(), p.getDni(), "Docente", Set.of("POSTULANTE"),
                                Set.of("NOMBRAMIENTO_POSTULAR"));
                        listos.countDown();
                        largada.await();
                        long t0 = System.nanoTime();
                        try {
                            adjudicacion.reservar(p.getId(), plazaId, actor);
                            exitos.incrementAndGet();
                        } catch (ConflictoException | PessimisticLockingFailureException e) {
                            rechazos.incrementAndGet();
                        } catch (RuntimeException e) {
                            inesperados.add(e.getClass().getSimpleName() + ": " + e.getMessage());
                        } finally {
                            latenciasMs.add((System.nanoTime() - t0) / 1_000_000);
                        }
                        return null;
                    });
                }
                assertThat(listos.await(30, TimeUnit.SECONDS)).isTrue();
                largada.countDown();
                hilos.shutdown();
                assertThat(hilos.awaitTermination(60, TimeUnit.SECONDS)).isTrue();
            }
            assertThat(inesperados).as("errores inesperados en la ronda " + ronda).isEmpty();
            assertThat(exitos.get()).as("ganadores en la ronda " + ronda).isEqualTo(1);
            assertThat(rechazos.get()).isEqualTo(DOCENTES - 1);
            long activas = jdbc.sql("select count(*) from reserva_plaza where plaza_id = ? and estado = 'ACTIVA'")
                    .param(plazaId).query(Long.class).single();
            assertThat(activas).isEqualTo(1);
            conflictos += rechazos.get();
            jdbc.sql("update reserva_plaza set estado = 'LIBERADA' where plaza_id = ?").param(plazaId).update();
        }
        long totalMs = (System.nanoTime() - inicio) / 1_000_000;
        informar(latenciasMs, conflictos, totalMs);
    }

    private record Preparacion(UUID convocatoriaId, List<Postulacion> docentes) {
    }

    private Preparacion preparar() {
        UUID convocatoriaId = tx.execute(s -> {
            var parametros = new Convocatoria.Parametros(new BigDecimal("60"), new BigDecimal("0.7"), new BigDecimal("0.3"),
                    new BigDecimal("15"), new BigDecimal("10"), List.of("Sede"), Instant.now(), 0, UnidadPlazo.HORAS, 30, 120,
                    DOCENTES, 0, 10_000, null);
            var c = new Convocatoria("ESTRES-" + System.nanoTime() % 1_000_000, "Estrés", 2026, parametros, Instant.now());
            c.avanzarA(Convocatoria.Fase.EXAMEN);
            c.avanzarA(Convocatoria.Fase.EVALUACION);
            c.abrirReclamos(Instant.now());
            c.avanzarA(Convocatoria.Fase.ADJUDICACION);
            c.marcarInicioAdjudicacion(Instant.now());
            return convocatorias.save(c).getId();
        });
        UUID ugel = instituciones.findByCodigoModular("0300001").orElseThrow().getUgelId();
        List<Postulacion> docentes = new ArrayList<>();
        for (int i = 0; i < DOCENTES; i++) {
            String dni = "4100%04d".formatted(i);
            UUID usuario = UUID.randomUUID();
            jdbc.sql("""
                    insert into usuario (id, dni, nombres, apellidos, hash_contrasena, creado_en)
                    values (?, ?, 'Docente', 'Estrés', 'sin-acceso', now()) on conflict (dni) do nothing
                    """).params(usuario, dni).update();
            UUID usuarioId = jdbc.sql("select id from usuario where dni = ?").param(dni).query(UUID.class).single();
            int puesto = i + 1;
            docentes.add(tx.execute(s -> {
                var postulacion = new Postulacion(convocatoriaId, usuarioId,
                        new Postulacion.DatosPersonales(dni, "N", "A", LocalDate.of(1990, 1, 1), "ICA", new Coordenada(-14.06, -75.72)),
                        new Postulacion.DatosPostulacion("9" + dni, dni + "@x.pe", "IESPP", 2015, "EDUCACION PRIMARIA", "PRIMARIA",
                                "EBR", ugel, Set.of(), false, false), Instant.now());
                var exp = motor.crear("NOMBRAMIENTO_DOCENTE", "Prueba de estrés", usuarioId, Map.of());
                postulacion.vincularExpediente(exp.id(), exp.codigo(), "APTO_ADJUDICACION");
                postulaciones.save(postulacion);
                var turno = new TurnoAdjudicacion(convocatoriaId, postulacion.getId(), puesto, Instant.now());
                turno.iniciar(Instant.now(), Duration.ofHours(2));
                turnos.save(turno);
                return postulacion;
            }));
        }
        return new Preparacion(convocatoriaId, docentes);
    }

    private static void informar(List<Long> latenciasMs, int conflictos, long totalMs) throws IOException {
        List<Long> orden = new ArrayList<>(latenciasMs);
        Collections.sort(orden);
        String informe = """
                Prueba de estrés C-03 · reserva atómica de plaza
                Rondas: %d · docentes simultáneos por ronda: %d · intentos: %d
                Ganadores por ronda: 1 en todas las rondas · rechazos correctos: %d · falsos positivos: 0
                Latencia por intento (ms): p50=%d  p95=%d  p99=%d  máx=%d
                Duración total: %.1f s
                """.formatted(RONDAS, DOCENTES, orden.size(), conflictos, percentil(orden, 50), percentil(orden, 95),
                percentil(orden, 99), orden.getLast(), totalMs / 1000.0);
        System.out.println(informe);
        Files.writeString(Path.of("target", "estres-reserva.txt"), informe);
    }

    private static long percentil(List<Long> ordenados, int p) {
        int i = (int) Math.ceil(p / 100.0 * ordenados.size()) - 1;
        return ordenados.get(Math.max(0, i));
    }
}
