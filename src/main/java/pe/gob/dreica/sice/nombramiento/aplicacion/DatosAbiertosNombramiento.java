package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import pe.gob.dreica.sice.compartido.datos.Minimizacion;
import pe.gob.dreica.sice.transparencia.ConjuntoDatos;
import pe.gob.dreica.sice.transparencia.ConjuntoDatos.Campo;

/**
 * Conjuntos de datos abiertos del concurso. Según la política aprobada, en datos abiertos no se publican nombres:
 * solo el DNI enmascarado (****1234) y datos agregados de la plaza.
 */
@Configuration(proxyBeanMethods = false)
class DatosAbiertosNombramiento {

    record Conjunto(String id, String titulo, String descripcion, String frecuencia, List<Campo> campos,
            java.util.function.Supplier<List<Map<String, Object>>> proveedor) implements ConjuntoDatos {
        public String tema() { return "Nombramiento docente"; }
        public List<Map<String, Object>> filas() { return proveedor.get(); }
    }

    private static final Campo CONVOCATORIA = new Campo("convocatoria", "texto", "Código de la convocatoria");

    @Bean
    ConjuntoDatos conjuntoPlazas(JdbcClient jdbc) {
        return new Conjunto("nombramiento-plazas", "Plazas del concurso de nombramiento",
                "Plazas convocadas con su institución educativa y estado (vacante, reservada o adjudicada).", "En tiempo real",
                List.of(CONVOCATORIA, new Campo("codigo_plaza", "texto", "Código de la plaza"),
                        new Campo("institucion", "texto", "Institución educativa"), new Campo("codigo_modular", "texto", "Código modular"),
                        new Campo("distrito", "texto", "Distrito"), new Campo("nivel", "texto", "Nivel educativo"),
                        new Campo("especialidad", "texto", "Especialidad"), new Campo("tipos", "texto", "EIB, RELIGIOSA o FRONTERA"),
                        new Campo("estado", "texto", "VACANTE, RESERVADA o ADJUDICADA")),
                () -> jdbc.sql("""
                        select c.codigo, p.codigo_plaza, i.nombre, i.codigo_modular, i.distrito, p.nivel, p.especialidad, p.tipos, p.estado
                        from plaza p join convocatoria c on c.id = p.convocatoria_id join institucion_educativa i on i.id = p.institucion_id
                        order by c.codigo, p.codigo_plaza
                        """).query((rs, n) -> fila("convocatoria", rs.getString(1), "codigo_plaza", rs.getString(2), "institucion", rs.getString(3),
                        "codigo_modular", rs.getString(4), "distrito", rs.getString(5), "nivel", rs.getString(6),
                        "especialidad", rs.getString(7), "tipos", rs.getString(8), "estado", rs.getString(9))).list());
    }

    @Bean
    ConjuntoDatos conjuntoResultados(JdbcClient jdbc) {
        return new Conjunto("nombramiento-resultados-examen", "Resultados del examen",
                "Puntaje y resultado de cada postulante (DNI enmascarado), una vez publicados.", "Por convocatoria",
                List.of(CONVOCATORIA, new Campo("dni", "texto", "DNI enmascarado"), new Campo("especialidad", "texto", "Especialidad"),
                        new Campo("puntaje", "número", "Puntaje del examen (vacío si no asistió)"),
                        new Campo("aprobado", "booleano", "Si alcanzó la nota mínima")),
                () -> jdbc.sql("""
                        select c.codigo, p.dni, p.especialidad, p.puntaje_examen, p.estado_expediente
                        from postulacion p join convocatoria c on c.id = p.convocatoria_id
                        where p.estado_expediente not in ('REGISTRO', 'INSCRITO') order by c.codigo, p.puntaje_examen desc nulls last
                        """).query((rs, n) -> fila("convocatoria", rs.getString(1), "dni", Minimizacion.dni(rs.getString(2)),
                        "especialidad", rs.getString(3), "puntaje", rs.getBigDecimal(4), "aprobado", !"NO_APROBO".equals(rs.getString(5)))).list());
    }

    @Bean
    ConjuntoDatos conjuntoMeritos(JdbcClient jdbc) {
        return new Conjunto("nombramiento-cuadro-meritos", "Cuadros de méritos definitivos",
                "Orden de mérito con el desglose de puntajes. Incluye el hash SHA-256 del cuadro publicado.", "Por convocatoria",
                List.of(CONVOCATORIA, new Campo("puesto", "número", "Orden de mérito"), new Campo("dni", "texto", "DNI enmascarado"),
                        new Campo("especialidad", "texto", "Especialidad"), new Campo("puntaje_examen", "número", "Examen"),
                        new Campo("puntaje_expediente", "número", "Evaluación del expediente"),
                        new Campo("bonificacion_pct", "número", "Bonificación de ley (%)"), new Campo("puntaje_total", "número", "Total"),
                        new Campo("sha256_cuadro", "texto", "Hash del cuadro publicado")),
                () -> jdbc.sql("""
                        select c.codigo, o.puesto, p.dni, p.especialidad, o.puntaje_examen, o.puntaje_expediente, o.bonificacion_pct,
                               o.puntaje_total, q.hash
                        from orden_merito o join cuadro_meritos q on q.id = o.cuadro_id join convocatoria c on c.id = q.convocatoria_id
                        join postulacion p on p.id = o.postulacion_id
                        where q.tipo = 'DEFINITIVO' order by c.codigo, o.puesto
                        """).query((rs, n) -> fila("convocatoria", rs.getString(1), "puesto", rs.getInt(2), "dni", Minimizacion.dni(rs.getString(3)),
                        "especialidad", rs.getString(4), "puntaje_examen", rs.getBigDecimal(5), "puntaje_expediente", rs.getBigDecimal(6),
                        "bonificacion_pct", rs.getBigDecimal(7), "puntaje_total", rs.getBigDecimal(8), "sha256_cuadro", rs.getString(9))).list());
    }

    @Bean
    ConjuntoDatos conjuntoAdjudicaciones(JdbcClient jdbc) {
        return new Conjunto("nombramiento-adjudicaciones", "Adjudicaciones de plazas",
                "Plazas adjudicadas, modalidad (en línea o asistida), hash del acta y resolución de nombramiento.", "En tiempo real",
                List.of(CONVOCATORIA, new Campo("codigo_plaza", "texto", "Plaza"), new Campo("institucion", "texto", "Institución educativa"),
                        new Campo("distrito", "texto", "Distrito"), new Campo("dni", "texto", "DNI enmascarado del docente"),
                        new Campo("fecha_adjudicacion", "fecha", "Fecha"), new Campo("modalidad", "texto", "EN_LINEA o ASISTIDA"),
                        new Campo("minutos_traslado", "número", "Tiempo de traslado estimado"),
                        new Campo("sha256_acta", "texto", "Hash del acta de adjudicación"),
                        new Campo("resolucion", "texto", "Número de la resolución firmada")),
                () -> jdbc.sql("""
                        select c.codigo, pl.codigo_plaza, i.nombre, i.distrito, p.dni, (a.adjudicada_en at time zone 'America/Lima')::date,
                               a.modalidad, a.tiempo_traslado_min, a.acta_sha256, r.numero
                        from adjudicacion a join plaza pl on pl.id = a.plaza_id join institucion_educativa i on i.id = pl.institucion_id
                        join postulacion p on p.id = a.postulacion_id join convocatoria c on c.id = a.convocatoria_id
                        left join resolucion r on r.adjudicacion_id = a.id and r.estado = 'FIRMADA'
                        where a.vigente order by a.adjudicada_en
                        """).query((rs, n) -> fila("convocatoria", rs.getString(1), "codigo_plaza", rs.getString(2), "institucion", rs.getString(3),
                        "distrito", rs.getString(4), "dni", Minimizacion.dni(rs.getString(5)), "fecha_adjudicacion", String.valueOf(rs.getDate(6)),
                        "modalidad", rs.getString(7), "minutos_traslado", rs.getInt(8), "sha256_acta", rs.getString(9),
                        "resolucion", rs.getString(10))).list());
    }

    private static Map<String, Object> fila(Object... claveValor) {
        Map<String, Object> f = new LinkedHashMap<>();
        for (int i = 0; i < claveValor.length; i += 2) {
            f.put((String) claveValor[i], claveValor[i + 1]);
        }
        return f;
    }
}
