package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import pe.gob.dreica.sice.nombramiento.dominio.Alerta.Severidad;
import pe.gob.dreica.sice.nombramiento.dominio.Alerta.Tipo;
import pe.gob.dreica.sice.nombramiento.dominio.VerificacionDocumento.Semaforo;

/**
 * Reglas que priorizan la revisión humana. Reciben datos ya consultados y devuelven alertas propuestas;
 * no tienen efectos ni rechazan nada.
 */
public final class MotorAlertas {

    private MotorAlertas() {
    }

    public record Entrada(Postulacion postulacion, List<VerificacionDocumento> verificaciones,
            Map<String, List<UUID>> duplicados, long otrasConMismoContacto, List<VinculoDeclarado> vinculos) {
    }

    public record Propuesta(Tipo tipo, Severidad severidad, String requisito, String detalle) {
    }

    public static List<Propuesta> evaluar(Entrada e) {
        var alertas = new ArrayList<Propuesta>();
        e.duplicados().forEach((requisito, otros) -> alertas.add(new Propuesta(Tipo.DOCUMENTO_DUPLICADO, Severidad.ALTA,
                requisito, "El mismo archivo (hash idéntico) figura en " + otros.size() + " expediente(s) de otros postulantes.")));
        for (VerificacionDocumento v : e.verificaciones()) {
            if (v.getResultado() == Semaforo.ROJO) {
                Tipo tipo = switch (v.getRequisitoCodigo()) {
                    case "TITULO", "CERTIFICADO_ESTUDIOS" -> Tipo.TITULO_NO_REGISTRADO;
                    case "ANTECEDENTES_PENALES" -> Tipo.ANTECEDENTES;
                    case "CERTIFICADO_SALUD" -> Tipo.VIGENCIA;
                    default -> Tipo.INCONSISTENCIA;
                };
                alertas.add(new Propuesta(tipo, Severidad.ALTA, v.getRequisitoCodigo(), v.getServicio() + ": " + v.getDetalle()));
            } else if (v.getResultado() == Semaforo.AMARILLO) {
                Tipo tipo = "CERTIFICADO_SALUD".equals(v.getRequisitoCodigo()) ? Tipo.VIGENCIA : Tipo.INCONSISTENCIA;
                alertas.add(new Propuesta(tipo, Severidad.MEDIA, v.getRequisitoCodigo(), v.getServicio() + ": " + v.getDetalle()));
            }
        }
        if (e.otrasConMismoContacto() > 0) {
            alertas.add(new Propuesta(Tipo.POSTULACION_SOSPECHOSA, Severidad.MEDIA, null,
                    "El celular o correo coincide con " + e.otrasConMismoContacto() + " otra(s) postulación(es) de la convocatoria."));
        }
        String apellidos = e.postulacion().getApellidos().toUpperCase();
        for (VinculoDeclarado v : e.vinculos()) {
            boolean porDni = e.postulacion().getDni().equals(v.getDniPariente());
            boolean porApellidos = v.getApellidos() != null && !v.getApellidos().isBlank() && apellidos.equals(v.getApellidos());
            if (porDni || porApellidos) {
                alertas.add(new Propuesta(Tipo.CONFLICTO_INTERES, Severidad.ALTA, null,
                        "Coincide con un vínculo declarado por un miembro del Comité (" + v.getParentesco() + ", "
                                + (porDni ? "por DNI" : "por apellidos") + "). Ese miembro debe abstenerse."));
            }
        }
        return alertas;
    }
}
