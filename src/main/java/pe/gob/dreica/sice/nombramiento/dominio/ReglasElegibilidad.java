package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.Set;

/** Qué plazas puede elegir un docente: requisitos de la plaza y, aparte, el rango de tiempo de traslado. */
public final class ReglasElegibilidad {

    private ReglasElegibilidad() {
    }

    public static boolean cumpleRequisitos(Postulacion p, Plaza plaza) {
        if (!plaza.getEspecialidad().equalsIgnoreCase(p.getEspecialidad())
                || !plaza.getNivel().equalsIgnoreCase(p.getNivel())
                || !plaza.getModalidad().equalsIgnoreCase(p.getModalidad())
                || !plaza.getInstitucion().getUgelId().equals(p.getUgelId())) {
            return false;
        }
        // Las plazas EIB, de Educación Religiosa o de frontera exigen haber postulado (y acreditado) ese tipo.
        Set<String> declarados = p.tipos();
        return declarados.containsAll(plaza.tiposPlaza());
    }

    public static boolean dentroDelRango(int minutos, int minimo, int maximo) {
        return minutos >= minimo && minutos <= maximo;
    }
}
