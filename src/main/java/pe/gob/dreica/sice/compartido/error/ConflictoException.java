package pe.gob.dreica.sice.compartido.error;

import org.springframework.http.HttpStatus;

/** La operación choca con el estado actual del recurso (transición inválida, duplicado, etc.). */
public class ConflictoException extends ErrorDominio {

    public ConflictoException(String codigo, String mensaje) {
        super(codigo, mensaje);
    }

    @Override
    public HttpStatus estadoHttp() {
        return HttpStatus.CONFLICT;
    }
}
