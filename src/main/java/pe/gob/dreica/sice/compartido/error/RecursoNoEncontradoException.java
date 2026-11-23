package pe.gob.dreica.sice.compartido.error;

import org.springframework.http.HttpStatus;

public class RecursoNoEncontradoException extends ErrorDominio {

    public RecursoNoEncontradoException(String recurso, Object id) {
        super("recurso-no-encontrado", recurso + " no encontrado: " + id);
    }

    @Override
    public HttpStatus estadoHttp() {
        return HttpStatus.NOT_FOUND;
    }
}
