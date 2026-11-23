package pe.gob.dreica.sice.tramite.spi;

import java.util.Map;
import java.util.UUID;

/**
 * Aporta atributos de negocio que las condiciones del checklist pueden evaluar
 * (p. ej. {@code tipoPlaza = [EIB, FRONTERA]}). Se combinan con los atributos guardados en el expediente.
 */
public interface ProveedorAtributos {

    String codigoTipoTramite();

    Map<String, Object> atributos(UUID expedienteId);
}
