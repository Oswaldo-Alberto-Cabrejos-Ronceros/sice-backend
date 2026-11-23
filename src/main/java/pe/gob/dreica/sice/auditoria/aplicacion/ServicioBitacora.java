package pe.gob.dreica.sice.auditoria.aplicacion;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.TreeSet;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.auditoria.dominio.CalculadoraHash;
import pe.gob.dreica.sice.auditoria.dominio.EventoAuditoria;
import pe.gob.dreica.sice.auditoria.dominio.RepositorioEventos;
import pe.gob.dreica.sice.compartido.evento.EventoAuditable;
import pe.gob.dreica.sice.compartido.json.JsonCanonico;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;

/**
 * Agrega eslabones a la bitácora. Escucha de forma síncrona y dentro de la transacción del publicador:
 * si la operación de negocio se revierte, su evento de auditoría también; no puede haber uno sin el otro.
 */
@Service
public class ServicioBitacora {

    /** Clave del candado consultivo de PostgreSQL que serializa las inserciones (cadena lineal). */
    static final long CANDADO_BITACORA = 7_301_001L;

    private final RepositorioEventos eventos;
    private final JdbcClient jdbc;
    private final Clock reloj;

    public ServicioBitacora(RepositorioEventos eventos, JdbcClient jdbc, Clock reloj) {
        this.eventos = eventos;
        this.jdbc = jdbc;
        this.reloj = reloj;
    }

    @EventListener
    @Transactional
    public void alPublicarse(EventoAuditable evento) {
        registrar(evento);
    }

    @Transactional
    public EventoAuditoria registrar(EventoAuditable evento) {
        jdbc.sql("select pg_advisory_xact_lock(?)::text").param(CANDADO_BITACORA).query(String.class).single();
        var ultimo = eventos.findFirstByOrderBySecuenciaDesc();
        long secuencia = ultimo.map(e -> e.getSecuencia() + 1).orElse(1L);
        String hashPrevio = ultimo.map(EventoAuditoria::getHash).orElse(CalculadoraHash.HASH_GENESIS);
        var actor = ContextoSeguridad.opcional();
        var nuevo = new EventoAuditoria(
                secuencia,
                reloj.instant().truncatedTo(ChronoUnit.MICROS),
                evento.actorId() != null ? evento.actorId() : actor.map(UsuarioActual::id).orElse(null),
                actor.map(a -> String.join(",", new TreeSet<>(a.roles()))).orElse(null),
                ContextoSeguridad.ipCliente(),
                evento.accion(),
                evento.tipoRecurso(),
                evento.recursoId(),
                evento.expedienteId(),
                evento.hito(),
                JsonCanonico.escribir(evento.datos()),
                hashPrevio);
        return eventos.save(nuevo);
    }
}
