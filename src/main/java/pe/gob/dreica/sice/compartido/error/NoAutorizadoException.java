package pe.gob.dreica.sice.compartido.error;

import org.springframework.http.HttpStatus;

public class NoAutorizadoException extends ErrorDominio {

    public NoAutorizadoException(String codigo, String mensaje) {
        super(codigo, mensaje);
    }

    @Override
    public HttpStatus estadoHttp() {
        return HttpStatus.UNAUTHORIZED;
    }
}
