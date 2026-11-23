package pe.gob.dreica.sice.integracion;

import java.time.LocalDate;
import java.util.Optional;

/** MINSA / EsSalud: validez del certificado de salud. */
public interface ServicioSalud {

    Optional<CertificadoSalud> consultar(String dni);

    record CertificadoSalud(String numero, String establecimiento, LocalDate emitidoEn, LocalDate vigenteHasta, boolean apto) {
    }
}
