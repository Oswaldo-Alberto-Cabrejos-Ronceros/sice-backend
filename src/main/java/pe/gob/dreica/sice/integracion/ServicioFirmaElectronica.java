package pe.gob.dreica.sice.integracion;

import java.time.Instant;
import java.util.UUID;

/**
 * Firma electrónica del ciudadano con código de un solo uso enviado por SMS (simulada). El código vincula al
 * firmante con el documento en el momento de la firma.
 */
public interface ServicioFirmaElectronica {

    /**
     * Envía un código al celular. {@code codigoVisible} solo viene informado en entornos de prueba
     * (sice.integracion.firma.mostrar-codigo=true) porque no hay pasarela SMS real.
     */
    SolicitudCodigo solicitarCodigo(UUID usuarioId, String celular, String proposito);

    /** Valida y consume el código. Falla tras 3 intentos o al vencer. */
    boolean validar(UUID usuarioId, String proposito, String codigo);

    record SolicitudCodigo(String celularEnmascarado, Instant expiraEn, String codigoVisible) {
    }
}
