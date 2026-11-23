package pe.gob.dreica.sice.compartido.error;

import org.springframework.http.HttpStatus;

/** Los datos son válidos en forma, pero incumplen una regla de negocio. */
public class ReglaNegocioException extends ErrorDominio {

    public ReglaNegocioException(String codigo, String mensaje) {
        super(codigo, mensaje);
    }

    @Override
    public HttpStatus estadoHttp() {
        return HttpStatus.UNPROCESSABLE_CONTENT;
    }
}
