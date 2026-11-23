package pe.gob.dreica.sice.transparencia.aplicacion;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import pe.gob.dreica.sice.auditoria.IntegridadBitacora;
import pe.gob.dreica.sice.transparencia.ConjuntoDatos;
import pe.gob.dreica.sice.transparencia.ConjuntoDatos.Campo;

/** Conjuntos de datos del núcleo: expedientes (sin datos personales) y anclas diarias de la bitácora. */
@Configuration(proxyBeanMethods = false)
class ConjuntosNucleo {

    record Conjunto(String id, String titulo, String descripcion, String tema, String frecuencia, List<Campo> campos,
            java.util.function.Supplier<List<Map<String, Object>>> proveedor) implements ConjuntoDatos {
        public List<Map<String, Object>> filas() {
            return proveedor.get();
        }
    }

    @Bean
    ConjuntoDatos conjuntoExpedientes(JdbcClient jdbc) {
        return new Conjunto("expedientes", "Expedientes y tiempos de atención",
                "Todos los expedientes del sistema con su estado y tiempos. No incluye datos del solicitante.",
                "Gestión documental", "En tiempo real",
                List.of(new Campo("codigo", "texto", "Código único del expediente"),
                        new Campo("tipo_tramite", "texto", "Tipo de trámite"),
                        new Campo("estado", "texto", "Estado actual"),
                        new Campo("concluido", "booleano", "Si el expediente terminó"),
                        new Campo("fecha_inicio", "fecha", "Fecha de registro (AAAA-MM-DD)"),
                        new Campo("fecha_cierre", "fecha", "Fecha de conclusión"),
                        new Campo("dias_atencion", "número", "Días calendario entre inicio y cierre (o hasta hoy)"),
                        new Campo("plazo_vencido", "booleano", "Si la etapa actual excede su plazo")),
                () -> jdbc.sql("""
                        select codigo, tipo_nombre, estado_nombre, es_final, abierto_en, cerrado_en, vence_en
                        from v_expediente_kpi order by abierto_en
                        """).query((rs, i) -> {
                    Map<String, Object> f = new LinkedHashMap<>();
                    var abierto = rs.getTimestamp(5).toInstant();
                    var cerrado = rs.getTimestamp(6) == null ? null : rs.getTimestamp(6).toInstant();
                    var vence = rs.getTimestamp(7) == null ? null : rs.getTimestamp(7).toInstant();
                    var fin = cerrado != null ? cerrado : java.time.Instant.now();
                    f.put("codigo", rs.getString(1));
                    f.put("tipo_tramite", rs.getString(2));
                    f.put("estado", rs.getString(3));
                    f.put("concluido", rs.getBoolean(4));
                    f.put("fecha_inicio", fecha(abierto));
                    f.put("fecha_cierre", cerrado == null ? null : fecha(cerrado));
                    f.put("dias_atencion", java.time.Duration.between(abierto, fin).toDays());
                    f.put("plazo_vencido", cerrado == null && vence != null && vence.isBefore(java.time.Instant.now()));
                    return f;
                }).list());
    }

    @Bean
    ConjuntoDatos conjuntoAnclas(IntegridadBitacora bitacora) {
        return new Conjunto("bitacora-anclas", "Anclas diarias de la bitácora de auditoría",
                "Último hash SHA-256 de cada día de la cadena de auditoría. Si alguien alterara un evento de ese día, "
                        + "el hash recalculado ya no coincidiría con el publicado aquí.",
                "Integridad", "Diaria",
                List.of(new Campo("fecha", "fecha", "Día (hora de Lima)"),
                        new Campo("eventos", "número", "Eventos registrados ese día"),
                        new Campo("ultima_secuencia", "número", "Número del último eslabón del día"),
                        new Campo("ultimo_hash", "texto", "Hash SHA-256 del último eslabón del día")),
                () -> bitacora.anclasDiarias(LocalDate.now().minusYears(1)).stream().map(a -> {
                    Map<String, Object> f = new LinkedHashMap<>();
                    f.put("fecha", a.fecha().toString());
                    f.put("eventos", a.eventos());
                    f.put("ultima_secuencia", a.ultimaSecuencia());
                    f.put("ultimo_hash", a.ultimoHash());
                    return f;
                }).toList());
    }

    private static String fecha(java.time.Instant i) {
        return i.atZone(pe.gob.dreica.sice.compartido.config.ConfigReloj.ZONA_LIMA).toLocalDate().toString();
    }
}
