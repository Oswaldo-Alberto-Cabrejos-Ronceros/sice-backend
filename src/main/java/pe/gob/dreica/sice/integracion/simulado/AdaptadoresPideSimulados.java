package pe.gob.dreica.sice.integracion.simulado;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.integracion.ServicioAntecedentes;
import pe.gob.dreica.sice.integracion.ServicioGradosTitulos;
import pe.gob.dreica.sice.integracion.ServicioReniec;
import pe.gob.dreica.sice.integracion.ServicioSalud;

/** Adaptadores simulados de la PIDE. Ver reglas de escenarios en {@link DatosSimulados}. */
final class AdaptadoresPideSimulados {

    private AdaptadoresPideSimulados() {
    }

    @Component
    static class ReniecSimulado extends Simulador implements ServicioReniec {

        ReniecSimulado(PropiedadesSimulacion p) {
            super(p, "RENIEC");
        }

        @Override
        public Optional<PersonaReniec> consultar(String dni) {
            simularLlamada();
            return DatosSimulados.esDniValido(dni) ? Optional.of(DatosSimulados.persona(dni)) : Optional.empty();
        }
    }

    @Component
    static class GradosTitulosSimulado extends Simulador implements ServicioGradosTitulos {

        GradosTitulosSimulado(PropiedadesSimulacion p) {
            super(p, "SUNEDU");
        }

        @Override
        public List<Grado> consultar(String dni) {
            simularLlamada();
            if (!DatosSimulados.esDniValido(dni) || DatosSimulados.ultimoDigito(dni) == 5) {
                return List.of();
            }
            String especialidad = DatosSimulados.especialidad(dni);
            var grados = new ArrayList<Grado>();
            grados.add(new Grado(TipoGrado.TITULO_PROFESIONAL, "PROFESOR(A) EN " + especialidad, especialidad,
                    "INSTITUTO DE EDUCACION SUPERIOR PEDAGOGICO PUBLICO DE ICA", LocalDate.of(2012, 12, 20), "MINEDU"));
            grados.add(new Grado(TipoGrado.CERTIFICADO_ESTUDIOS, "CERTIFICADO DE ESTUDIOS", especialidad,
                    "INSTITUTO DE EDUCACION SUPERIOR PEDAGOGICO PUBLICO DE ICA", LocalDate.of(2012, 12, 10), "MINEDU"));
            if (DatosSimulados.ultimoDigito(dni) % 2 == 0) {
                grados.add(new Grado(TipoGrado.SEGUNDA_ESPECIALIDAD, "SEGUNDA ESPECIALIDAD EN DIDACTICA", especialidad,
                        "UNIVERSIDAD NACIONAL SAN LUIS GONZAGA", LocalDate.of(2018, 7, 1), "SUNEDU"));
            }
            return grados;
        }
    }

    @Component
    static class AntecedentesSimulado extends Simulador implements ServicioAntecedentes {

        private final Clock reloj;

        AntecedentesSimulado(PropiedadesSimulacion p, Clock reloj) {
            super(p, "PNP_PJ");
            this.reloj = reloj;
        }

        @Override
        public ResultadoAntecedentes consultar(String dni) {
            simularLlamada();
            boolean registra = DatosSimulados.ultimoDigito(dni) == 7;
            return new ResultadoAntecedentes(registra, false, false, reloj.instant());
        }
    }

    @Component
    static class SaludSimulado extends Simulador implements ServicioSalud {

        private final Clock reloj;

        SaludSimulado(PropiedadesSimulacion p, Clock reloj) {
            super(p, "MINSA");
            this.reloj = reloj;
        }

        @Override
        public Optional<CertificadoSalud> consultar(String dni) {
            simularLlamada();
            int digito = DatosSimulados.ultimoDigito(dni);
            if (digito == 9) {
                throw caido();
            }
            LocalDate hoy = LocalDate.now(reloj);
            LocalDate emitido = digito == 8 ? hoy.minusMonths(14) : hoy.minusMonths(2);
            return Optional.of(new CertificadoSalud("CS-" + dni, "HOSPITAL REGIONAL DE ICA", emitido,
                    emitido.plusMonths(12), true));
        }
    }
}
