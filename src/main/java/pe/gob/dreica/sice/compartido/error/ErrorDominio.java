package pe.gob.dreica.sice.compartido.error;

import org.springframework.http.HttpStatus;

/** Error de negocio que se traduce a un ProblemDetail (RFC 9457) con un tipo propio. */
public abstract class ErrorDominio extends RuntimeException {

    private final String codigo;

    protected ErrorDominio(String codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    public String codigo() {
        return codigo;
    }

    public abstract HttpStatus estadoHttp();
}
