package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.indicadores.ProveedorIndicadores;

/**
 * KPI propios del concurso: efectividad del motor de alertas (human-in-the-loop), resultado de la verificación PIDE,
 * reclamos y adjudicación (concurrencia y brecha digital).
 */
@Component
class IndicadoresNombramiento implements ProveedorIndicadores {

    private final JdbcClient jdbc;

    IndicadoresNombramiento(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String codigoTipoTramite() {
        return Nombramiento.TIPO;
    }

    @Override
    public List<Indicador> indicadores(Instant desde, Instant hasta) {
        var lista = new ArrayList<Indicador>();
        long[] alertas = fila("""
                select count(*), count(*) filter (where a.estado = 'CONFIRMADA'), count(*) filter (where a.estado = 'DESCARTADA'),
                       count(*) filter (where a.estado = 'PENDIENTE')
                from alerta a join postulacion p on p.id = a.postulacion_id where p.inscrito_en >= ? and p.inscrito_en < ?
                """, desde, hasta, 4);
        lista.add(new Indicador("alertas_generadas", "Alertas generadas", (double) alertas[0], "alertas",
                "Alertas del motor de reglas (duplicados, inconsistencias, antecedentes, conflicto de interés)."));
        lista.add(new Indicador("alertas_confirmadas", "Alertas confirmadas por el Comité", (double) alertas[1], "alertas",
                "Alertas que el Comité confirmó tras revisarlas."));
        lista.add(new Indicador("pct_alertas_confirmadas", "Precisión de las alertas", pct(alertas[1], alertas[1] + alertas[2]), "%",
                "Confirmadas / (confirmadas + descartadas). Mide cuánto ayuda el motor a priorizar."));
        lista.add(new Indicador("alertas_pendientes", "Alertas sin revisar", (double) alertas[3], "alertas", "Alertas pendientes de decisión humana."));

        long[] pide = fila("""
                select count(*), count(*) filter (where v.resultado = 'VERDE'), count(*) filter (where v.resultado = 'GRIS' and v.servicio <> 'MANUAL')
                from verificacion_documento v join postulacion p on p.id = v.postulacion_id where p.inscrito_en >= ? and p.inscrito_en < ?
                """, desde, hasta, 3);
        lista.add(new Indicador("pct_documentos_verdes", "Documentos verificados automáticamente", pct(pide[1], pide[0]), "%",
                "Documentos en verde tras consultar la PIDE (no requieren revisión detallada)."));
        lista.add(new Indicador("consultas_pide_sin_respuesta", "Consultas PIDE sin respuesta", (double) pide[2], "consultas",
                "Servicios caídos o lentos: el documento pasó a revisión manual (plan B)."));

        long[] reclamos = fila("""
                select count(*), count(*) filter (where r.estado = 'FUNDADO')
                from reclamo r join postulacion p on p.id = r.postulacion_id where p.inscrito_en >= ? and p.inscrito_en < ?
                """, desde, hasta, 2);
        lista.add(new Indicador("reclamos", "Reclamos presentados", (double) reclamos[0], "reclamos", "Reclamos al cuadro de méritos preliminar."));
        lista.add(new Indicador("reclamos_fundados", "Reclamos fundados", (double) reclamos[1], "reclamos", "Reclamos declarados fundados por el Comité."));

        long[] adj = fila("""
                select count(*), count(*) filter (where a.modalidad = 'ASISTIDA')
                from adjudicacion a join postulacion p on p.id = a.postulacion_id
                where a.vigente and p.inscrito_en >= ? and p.inscrito_en < ?
                """, desde, hasta, 2);
        lista.add(new Indicador("plazas_adjudicadas", "Plazas adjudicadas", (double) adj[0], "plazas", "Adjudicaciones vigentes."));
        lista.add(new Indicador("pct_adjudicacion_asistida", "Adjudicación asistida", pct(adj[1], adj[0]), "%",
                "Docentes atendidos en sede por no contar con internet (brecha digital)."));
        long[] reservas = fila("""
                select count(*) filter (where r.estado = 'EXPIRADA'), count(*)
                from reserva_plaza r join postulacion p on p.id = r.postulacion_id where p.inscrito_en >= ? and p.inscrito_en < ?
                """, desde, hasta, 2);
        lista.add(new Indicador("reservas_expiradas", "Reservas no confirmadas a tiempo", (double) reservas[0], "reservas",
                "Plazas que volvieron a la lista porque el docente no confirmó en el tiempo límite."));
        return lista;
    }

    private long[] fila(String sql, Instant desde, Instant hasta, int columnas) {
        return jdbc.sql(sql).params(java.sql.Timestamp.from(desde), java.sql.Timestamp.from(hasta)).query((rs, i) -> {
            long[] r = new long[columnas];
            for (int c = 0; c < columnas; c++) {
                r[c] = rs.getLong(c + 1);
            }
            return r;
        }).single();
    }

    private static Double pct(long parte, long total) {
        return total == 0 ? null : Math.round(10000.0 * parte / total) / 100.0;
    }
}
