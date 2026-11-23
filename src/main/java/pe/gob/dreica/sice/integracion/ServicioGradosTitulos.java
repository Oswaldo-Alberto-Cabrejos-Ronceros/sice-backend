package pe.gob.dreica.sice.integracion;

import java.time.LocalDate;
import java.util.List;

/** SUNEDU (grados y títulos universitarios) y MINEDU (títulos pedagógicos y segunda especialidad). */
public interface ServicioGradosTitulos {

    List<Grado> consultar(String dni);

    enum TipoGrado { BACHILLER, TITULO_PROFESIONAL, SEGUNDA_ESPECIALIDAD, CERTIFICADO_ESTUDIOS }

    record Grado(TipoGrado tipo, String denominacion, String especialidad, String institucion, LocalDate fecha,
            String fuente) {
    }
}
