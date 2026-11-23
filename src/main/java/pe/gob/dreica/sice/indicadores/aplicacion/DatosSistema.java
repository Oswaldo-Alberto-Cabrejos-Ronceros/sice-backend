package pe.gob.dreica.sice.indicadores.aplicacion;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Lectura de las vistas que publica el motor de trámites (V9): {@code v_expediente_kpi}, {@code v_hito_expediente},
 * {@code v_hito_definicion}, {@code v_subsanacion} y {@code v_cumplimiento_plazo}. Las vistas son el contrato de
 * lectura: el motor puede cambiar sus tablas sin romper los indicadores.
 */
@Component
class DatosSistema {

    private final JdbcClient jdbc;

    DatosSistema(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    record Expediente(UUID id, String codigo, String tipoTramite, String estado, boolean esFinal, Instant abiertoEn,
            Instant cerradoEn, Instant venceEn, int observaciones, Map<String, Instant> hitos, double diasSubsanacion,
            long eventosAuditoria) {
    }

    record Hito(String codigo, String nombre, int orden) {
    }

    List<Hito> hitos(String tipoTramite) {
        return jdbc.sql("select codigo, nombre, orden from v_hito_definicion where tipo_tramite = ? order by orden")
                .param(tipoTramite).query((rs, i) -> new Hito(rs.getString(1), rs.getString(2), rs.getInt(3))).list();
    }

    List<Map<String, Object>> tipos() {
        return jdbc.sql("select tipo_tramite, max(tipo_nombre), count(*) from v_expediente_kpi group by tipo_tramite order by 1")
                .query((rs, i) -> Map.<String, Object>of("codigo", rs.getString(1), "nombre", rs.getString(2), "expedientes", rs.getLong(3)))
                .list();
    }

    List<Expediente> expedientes(String tipoTramite, Instant desde, Instant hasta) {
        Map<UUID, Map<String, Instant>> hitos = new HashMap<>();
        jdbc.sql("""
                select h.expediente_id, h.hito, h.ocurrido_en from v_hito_expediente h
                join v_expediente_kpi e on e.id = h.expediente_id
                where e.tipo_tramite = ? and e.abierto_en >= ? and e.abierto_en < ?
                """).params(tipoTramite, ts(desde), ts(hasta))
                .query((rs, i) -> hitos.computeIfAbsent(rs.getObject(1, UUID.class), k -> new LinkedHashMap<>())
                        .put(rs.getString(2), rs.getTimestamp(3).toInstant()))
                .list();
        Map<UUID, Double> subsanacion = new HashMap<>();
        jdbc.sql("""
                select s.expediente_id, sum(extract(epoch from (s.subsanado_en - s.observado_en))) / 86400.0
                from v_subsanacion s join v_expediente_kpi e on e.id = s.expediente_id
                where s.subsanado_en is not null and e.tipo_tramite = ? group by s.expediente_id
                """).param(tipoTramite).query((rs, i) -> subsanacion.put(rs.getObject(1, UUID.class), rs.getDouble(2))).list();
        return jdbc.sql("""
                select e.id, e.codigo, e.tipo_tramite, e.estado_nombre, e.es_final, e.abierto_en, e.cerrado_en, e.vence_en,
                       e.observaciones, e.eventos_auditoria
                from v_expediente_kpi e
                where e.tipo_tramite = ? and e.abierto_en >= ? and e.abierto_en < ?
                order by e.abierto_en
                """).params(tipoTramite, ts(desde), ts(hasta)).query((rs, i) -> {
            UUID id = rs.getObject(1, UUID.class);
            return new Expediente(id, rs.getString(2), rs.getString(3), rs.getString(4), rs.getBoolean(5),
                    rs.getTimestamp(6).toInstant(), instante(rs.getTimestamp(7)), instante(rs.getTimestamp(8)), rs.getInt(9),
                    hitos.getOrDefault(id, Map.of()), subsanacion.getOrDefault(id, -1.0), rs.getLong(10));
        }).list();
    }

    /** Etapas cerradas con plazo: cuántas se atendieron antes de vencer. */
    long[] cumplimientoPlazos(String tipoTramite, Instant desde, Instant hasta) {
        List<long[]> r = new ArrayList<>();
        jdbc.sql("""
                select count(*) filter (where c.ocurrido_en <= c.vencia_en), count(*)
                from v_cumplimiento_plazo c join v_expediente_kpi e on e.id = c.expediente_id
                where e.tipo_tramite = ? and e.abierto_en >= ? and e.abierto_en < ?
                """).params(tipoTramite, ts(desde), ts(hasta)).query((rs, i) -> r.add(new long[] {rs.getLong(1), rs.getLong(2)})).list();
        return r.isEmpty() ? new long[] {0, 0} : r.getFirst();
    }

    private static java.sql.Timestamp ts(Instant i) {
        return java.sql.Timestamp.from(i);
    }

    private static Instant instante(java.sql.Timestamp t) {
        return t == null ? null : t.toInstant();
    }
}
