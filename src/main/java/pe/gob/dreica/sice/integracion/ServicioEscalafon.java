package pe.gob.dreica.sice.integracion;

import java.time.LocalDate;

/** Sistema de escalafón / personal (AYNI-NEXUS en el MINEDU). */
public interface ServicioEscalafon {

    String registrarNombramiento(String dni, String codigoPlaza, String codigoModular, String numeroResolucion,
            LocalDate fechaInicio);
}
