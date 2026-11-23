package pe.gob.dreica.sice.integracion;

import java.time.Instant;

/** Firma digital con certificado (funcionarios). Puerto preparado para Firma Perú / PAdES. */
public interface ServicioFirmaDigital {

    FirmaDigital firmar(byte[] documento, String firmanteNombre, String firmanteDni, String cargo);

    /** @param simulada siempre verdadero mientras no exista integración con una entidad de certificación. */
    record FirmaDigital(String certificadoSerie, String emisor, String algoritmo, String sha256Documento,
            Instant firmadoEn, boolean simulada) {
    }
}
