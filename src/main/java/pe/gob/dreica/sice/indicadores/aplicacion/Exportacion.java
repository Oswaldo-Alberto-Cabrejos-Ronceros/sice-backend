package pe.gob.dreica.sice.indicadores.aplicacion;

import java.time.LocalDate;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.hash.Hashes;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;

/** Genera la ficha y deja constancia de la exportación (con su hash) en la bitácora. */
@Service
public class Exportacion {

    private final ServicioIndicadores indicadores;
    private final ExportadorFicha exportador;
    private final ApplicationEventPublisher eventos;

    Exportacion(ServicioIndicadores indicadores, ExportadorFicha exportador, ApplicationEventPublisher eventos) {
        this.indicadores = indicadores;
        this.exportador = exportador;
        this.eventos = eventos;
    }

    @Transactional
    public Archivo ficha(String tipoTramite, LocalDate desde, LocalDate hasta, String formato) {
        var ficha = indicadores.ficha(tipoTramite, desde, hasta);
        String base = "ficha-" + tipoTramite.toLowerCase() + "-" + desde + "_" + hasta;
        Archivo archivo = switch (formato) {
            case "csv" -> new Archivo(base + ".csv", "text/csv;charset=UTF-8", exportador.csv(ficha));
            case "xlsx" -> new Archivo(base + ".xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    exportador.excel(ficha, tipoTramite));
            default -> throw new ReglaNegocioException("formato-invalido", "Formatos disponibles: csv, xlsx.");
        };
        eventos.publishEvent(new FichaExportada(archivo.nombre(), Hashes.sha256(archivo.contenido()), ficha.filas().size(),
                ContextoSeguridad.idActualONulo()));
        return archivo;
    }

    public record Archivo(String nombre, String tipoContenido, byte[] contenido) {
    }

    record FichaExportada(String nombre, String sha256, int filas, java.util.UUID actorId)
            implements pe.gob.dreica.sice.compartido.evento.EventoAuditable {
        public String accion() { return "FICHA_EXPORTADA"; }
        public String tipoRecurso() { return "INDICADORES"; }
        public String recursoId() { return nombre; }
        public Map<String, Object> datos() { return Map.of("sha256", sha256, "filas", filas); }
    }
}
