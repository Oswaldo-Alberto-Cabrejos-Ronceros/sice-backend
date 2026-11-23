package pe.gob.dreica.sice.integracion;

import java.time.LocalDate;
import java.util.Optional;

/** RENIEC vía PIDE: identidad, domicilio y lugar de nacimiento. */
public interface ServicioReniec {

    Optional<PersonaReniec> consultar(String dni);

    record PersonaReniec(String dni, String nombres, String apellidoPaterno, String apellidoMaterno,
            LocalDate fechaNacimiento, LocalDate fechaEmision, Domicilio domicilio, String paisNacimiento,
            String departamentoNacimiento) {

        public String apellidos() {
            return apellidoPaterno + " " + apellidoMaterno;
        }

        public boolean peruanoDeNacimiento() {
            return "PERU".equalsIgnoreCase(paisNacimiento);
        }
    }

    record Domicilio(String departamento, String provincia, String distrito, String direccion, Coordenada ubicacion) {

        public String texto() {
            return direccion + ", " + distrito + ", " + provincia + ", " + departamento;
        }
    }
}
