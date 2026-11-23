package pe.gob.dreica.sice.nombramiento.dominio;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import pe.gob.dreica.sice.integracion.ServicioAntecedentes.ResultadoAntecedentes;
import pe.gob.dreica.sice.integracion.ServicioGradosTitulos.Grado;
import pe.gob.dreica.sice.integracion.ServicioGradosTitulos.TipoGrado;
import pe.gob.dreica.sice.integracion.ServicioReniec.PersonaReniec;
import pe.gob.dreica.sice.integracion.ServicioSalud.CertificadoSalud;
import pe.gob.dreica.sice.nombramiento.dominio.VerificacionDocumento.Semaforo;

/** Cómo se traduce la respuesta de cada servicio de la PIDE en el semáforo de un documento. */
public final class ReglasVerificacion {

    public record Resultado(Semaforo semaforo, String detalle) {
    }

    private ReglasVerificacion() {
    }

    public static Resultado dni(Postulacion p, Optional<PersonaReniec> persona) {
        if (persona.isEmpty()) {
            return new Resultado(Semaforo.ROJO, "RENIEC no registra el DNI " + p.getDni() + ".");
        }
        boolean coincide = persona.get().nombres().equalsIgnoreCase(p.getNombres())
                && persona.get().apellidos().equalsIgnoreCase(p.getApellidos());
        return coincide ? new Resultado(Semaforo.VERDE, "Identidad confirmada por RENIEC.")
                : new Resultado(Semaforo.AMARILLO, "Los nombres registrados no coinciden con RENIEC.");
    }

    public static Resultado partidaNacimiento(Optional<PersonaReniec> persona) {
        if (persona.isEmpty()) {
            return new Resultado(Semaforo.ROJO, "RENIEC no registra al postulante.");
        }
        return persona.get().peruanoDeNacimiento()
                ? new Resultado(Semaforo.VERDE, "Peruano de nacimiento (" + persona.get().departamentoNacimiento() + ").")
                : new Resultado(Semaforo.ROJO, "RENIEC registra nacimiento en " + persona.get().paisNacimiento() + ".");
    }

    public static Resultado titulo(Postulacion p, List<Grado> grados) {
        var titulo = grados.stream().filter(g -> g.tipo() == TipoGrado.TITULO_PROFESIONAL).findFirst();
        if (titulo.isEmpty()) {
            return new Resultado(Semaforo.ROJO, "No se encontró título profesional registrado.");
        }
        return titulo.get().especialidad().equalsIgnoreCase(p.getEspecialidad())
                ? new Resultado(Semaforo.VERDE, titulo.get().denominacion() + " · " + titulo.get().institucion())
                : new Resultado(Semaforo.AMARILLO, "El título registrado es de " + titulo.get().especialidad()
                        + " y postula a " + p.getEspecialidad() + ".");
    }

    public static Resultado certificadoEstudios(List<Grado> grados) {
        return grados.stream().anyMatch(g -> g.tipo() == TipoGrado.CERTIFICADO_ESTUDIOS)
                ? new Resultado(Semaforo.VERDE, "Estudios registrados en MINEDU.")
                : new Resultado(Semaforo.AMARILLO, "MINEDU no registra el certificado; revisar el PDF.");
    }

    public static Resultado segundaEspecialidad(List<Grado> grados) {
        return grados.stream().anyMatch(g -> g.tipo() == TipoGrado.SEGUNDA_ESPECIALIDAD)
                ? new Resultado(Semaforo.VERDE, "Segunda especialidad registrada.")
                : new Resultado(Semaforo.AMARILLO, "No se encontró la segunda especialidad en SUNEDU/MINEDU.");
    }

    public static Resultado antecedentes(ResultadoAntecedentes r) {
        return r.limpio() ? new Resultado(Semaforo.VERDE, "Sin antecedentes penales, judiciales ni policiales.")
                : new Resultado(Semaforo.ROJO, "Registra antecedentes"
                        + (r.penales() ? " penales" : "") + (r.judiciales() ? " judiciales" : "") + (r.policiales() ? " policiales" : "") + ".");
    }

    public static Resultado salud(Optional<CertificadoSalud> certificado, LocalDate hoy) {
        if (certificado.isEmpty()) {
            return new Resultado(Semaforo.ROJO, "MINSA no registra el certificado.");
        }
        var c = certificado.get();
        if (!c.apto()) {
            return new Resultado(Semaforo.ROJO, "El certificado no declara aptitud.");
        }
        return c.vigenteHasta().isBefore(hoy)
                ? new Resultado(Semaforo.AMARILLO, "Certificado vencido el " + c.vigenteHasta() + ".")
                : new Resultado(Semaforo.VERDE, "Certificado " + c.numero() + " vigente hasta " + c.vigenteHasta() + ".");
    }
}
