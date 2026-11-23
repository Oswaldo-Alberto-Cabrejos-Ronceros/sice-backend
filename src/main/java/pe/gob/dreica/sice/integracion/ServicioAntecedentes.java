package pe.gob.dreica.sice.integracion;

import java.time.Instant;

/** PNP (antecedentes policiales) y Poder Judicial (antecedentes penales y judiciales). */
public interface ServicioAntecedentes {

    ResultadoAntecedentes consultar(String dni);

    record ResultadoAntecedentes(boolean penales, boolean judiciales, boolean policiales, Instant consultadoEn) {

        public boolean limpio() {
            return !penales && !judiciales && !policiales;
        }
    }
}
