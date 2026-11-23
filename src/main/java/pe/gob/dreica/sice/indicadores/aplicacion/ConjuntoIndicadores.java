package pe.gob.dreica.sice.indicadores.aplicacion;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.transparencia.ConjuntoDatos;

/** Publica en datos abiertos los indicadores de gestión de los últimos 12 meses por tipo de trámite. */
@Component
class ConjuntoIndicadores implements ConjuntoDatos {

    private final ServicioIndicadores indicadores;

    ConjuntoIndicadores(ServicioIndicadores indicadores) {
        this.indicadores = indicadores;
    }

    public String id() { return "indicadores-gestion"; }
    public String titulo() { return "Indicadores de gestión por tipo de trámite"; }
    public String descripcion() { return "Tiempos de atención, observaciones y cumplimiento de plazos de los últimos 12 meses, del sistema y de la línea base del proceso manual."; }
    public String tema() { return "Indicadores"; }
    public String frecuencia() { return "Diaria"; }

    public List<Campo> campos() {
        return List.of(new Campo("tipo_tramite", "texto", "Código del tipo de trámite"),
                new Campo("origen", "texto", "SISTEMA (TO-BE) o LINEA_BASE (proceso manual AS-IS)"),
                new Campo("expedientes", "número", "Expedientes considerados"),
                new Campo("ciclo_media_dias", "número", "Tiempo medio de ciclo del primer al último hito (días)"),
                new Campo("ciclo_mediana_dias", "número", "Mediana del tiempo de ciclo (días)"),
                new Campo("pct_observados", "número", "Porcentaje de expedientes observados"),
                new Campo("subsanacion_media_dias", "número", "Tiempo medio de subsanación (días)"));
    }

    public List<Map<String, Object>> filas() {
        LocalDate hasta = LocalDate.now();
        LocalDate desde = hasta.minusMonths(12);
        var filas = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> t : indicadores.tipos()) {
            var r = indicadores.resumen((String) t.get("codigo"), desde, hasta);
            filas.add(fila(r.tipoTramite(), "SISTEMA", r.sistema()));
            if (r.lineaBase() != null) {
                filas.add(fila(r.tipoTramite(), "LINEA_BASE", r.lineaBase()));
            }
        }
        return filas;
    }

    private static Map<String, Object> fila(String tipo, String origen, ServicioIndicadores.Medicion m) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("tipo_tramite", tipo);
        f.put("origen", origen);
        f.put("expedientes", m.expedientes());
        f.put("ciclo_media_dias", m.cicloHitosMediaDias());
        f.put("ciclo_mediana_dias", m.cicloHitosMedianaDias());
        f.put("pct_observados", m.pctObservados());
        f.put("subsanacion_media_dias", m.subsanacionMediaDias());
        return f;
    }
}
