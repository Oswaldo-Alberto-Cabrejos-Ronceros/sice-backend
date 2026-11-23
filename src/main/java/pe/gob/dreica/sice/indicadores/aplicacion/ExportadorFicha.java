package pe.gob.dreica.sice.indicadores.aplicacion;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.List;

import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.compartido.config.ConfigReloj;
import pe.gob.dreica.sice.compartido.datos.Csv;

/** P-17: ficha de registro de tiempo y trazabilidad en CSV o Excel (.xlsx). */
@Component
class ExportadorFicha {

    byte[] csv(ServicioIndicadores.Ficha ficha) {
        return Csv.escribir(ficha.cabecera(), ficha.filas());
    }

    byte[] excel(ServicioIndicadores.Ficha ficha, String tipoTramite) {
        try (var salida = new ByteArrayOutputStream()) {
            Workbook libro = new Workbook(salida, "SICE-DREI", "1.0");
            Worksheet hoja = libro.newWorksheet("Ficha");
            List<String> cabecera = ficha.cabecera();
            for (int c = 0; c < cabecera.size(); c++) {
                hoja.value(0, c, cabecera.get(c));
                hoja.style(0, c).bold().fillColor("E8EEF4").set();
            }
            for (int r = 0; r < ficha.filas().size(); r++) {
                List<Object> fila = ficha.filas().get(r);
                for (int c = 0; c < fila.size(); c++) {
                    Object v = fila.get(c);
                    if (v instanceof Number n) {
                        hoja.value(r + 1, c, n);
                    } else if (v instanceof Instant i) {
                        hoja.value(r + 1, c, i.atZone(ConfigReloj.ZONA_LIMA).toLocalDateTime());
                        hoja.style(r + 1, c).format("dd/mm/yyyy hh:mm").set();
                    } else if (v instanceof Boolean b) {
                        hoja.value(r + 1, c, b ? "Sí" : "No");
                    } else if (v != null) {
                        hoja.value(r + 1, c, v.toString());
                    }
                }
            }
            hoja.freezePane(0, 1);
            Worksheet meta = libro.newWorksheet("Metadatos");
            meta.value(0, 0, "Tipo de trámite");
            meta.value(0, 1, tipoTramite);
            meta.value(1, 0, "Generada");
            meta.value(1, 1, ficha.generadaEn().atZone(ConfigReloj.ZONA_LIMA).toLocalDateTime().toString());
            meta.value(2, 0, "Eventos en la bitácora");
            meta.value(2, 1, ficha.eventosBitacora());
            meta.value(3, 0, "Cadena de hashes íntegra");
            meta.value(3, 1, ficha.cadenaIntegra() ? "Sí" : "No");
            meta.value(4, 0, "Origen");
            meta.value(4, 1, "SISTEMA = registrado por SICE-DREI (TO-BE); LINEA_BASE = proceso manual (AS-IS)");
            libro.finish();
            return salida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
