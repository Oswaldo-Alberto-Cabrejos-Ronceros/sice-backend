package pe.gob.dreica.sice.identidad;

import java.util.UUID;

/** Consulta de consentimientos para otros módulos (p. ej. no se inscribe a quien no consintió). */
public interface RegistroConsentimientos {

    String FINALIDAD_TRAMITES = "TRATAMIENTO_DATOS_TRAMITES";

    boolean tieneVigente(UUID usuarioId, String finalidad);
}
