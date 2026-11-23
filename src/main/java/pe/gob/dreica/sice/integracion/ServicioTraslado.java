package pe.gob.dreica.sice.integracion;

/** Tiempo estimado de traslado (minutos) entre el domicilio del docente y la institución educativa. */
public interface ServicioTraslado {

    int minutos(Coordenada origen, Coordenada destino, boolean destinoRural);
}
