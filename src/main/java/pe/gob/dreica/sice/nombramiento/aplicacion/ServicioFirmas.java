package pe.gob.dreica.sice.nombramiento.aplicacion;

import org.springframework.stereotype.Service;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.integracion.ServicioFirmaElectronica;

/** Firma electrónica del postulante con código de un solo uso enviado al celular. */
@Service
public class ServicioFirmas {

    private final ServicioFirmaElectronica firma;

    public ServicioFirmas(ServicioFirmaElectronica firma) {
        this.firma = firma;
    }

    public ServicioFirmaElectronica.SolicitudCodigo solicitar(UsuarioActual actor, String proposito, String celular) {
        if (!Nombramiento.Proposito.TODOS.contains(proposito)) {
            throw new ReglaNegocioException("proposito-invalido", "Propósito de firma desconocido.");
        }
        if (celular == null || !celular.matches("9\\d{8}")) {
            throw new ReglaNegocioException("celular-invalido", "Indique un celular válido para recibir el código.");
        }
        return firma.solicitarCodigo(actor.id(), celular, proposito);
    }

    public void exigir(UsuarioActual actor, String proposito, String codigo) {
        if (!firma.validar(actor.id(), proposito, codigo)) {
            throw new ReglaNegocioException("firma-invalida",
                    "El código de firma es incorrecto o venció. Solicite uno nuevo.");
        }
    }
}
