package pe.gob.dreica.sice.compartido.error;

import java.net.URI;
import java.util.List;
import java.util.Map;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Traduce toda excepción a ProblemDetail. Nunca expone trazas ni mensajes internos al cliente. */
@RestControllerAdvice
public class ManejadorGlobalErrores extends ResponseEntityExceptionHandler {

    public static final String BASE_TIPO = "https://sice.dreica.gob.pe/problemas/";
    private static final Logger log = LoggerFactory.getLogger(ManejadorGlobalErrores.class);

    @ExceptionHandler(ErrorDominio.class)
    ProblemDetail errorDominio(ErrorDominio ex) {
        return problema(ex.estadoHttp(), ex.codigo(), ex.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail accesoDenegado(AccessDeniedException ex) {
        return problema(HttpStatus.FORBIDDEN, "acceso-denegado", "No tiene permiso para realizar esta acción.");
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    ProblemDetail recursoBloqueado(PessimisticLockingFailureException ex) {
        return problema(HttpStatus.CONFLICT, "recurso-ocupado",
                "Otro usuario está operando sobre este recurso en este momento. Intente con otra opción.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integridad(DataIntegrityViolationException ex) {
        log.warn("Violación de integridad: {}", ex.getMostSpecificCause().getMessage());
        return problema(HttpStatus.CONFLICT, "conflicto-datos",
                "La operación entra en conflicto con datos existentes (registro duplicado o ya tomado).");
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail concurrencia(ObjectOptimisticLockingFailureException ex) {
        return problema(HttpStatus.CONFLICT, "modificacion-concurrente",
                "El recurso fue modificado por otro usuario. Actualice e intente de nuevo.");
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail restricciones(ConstraintViolationException ex) {
        var pd = problema(HttpStatus.BAD_REQUEST, "datos-invalidos", "Los datos enviados no son válidos.");
        pd.setProperty("errores", ex.getConstraintViolations().stream()
                .map(v -> Map.of("campo", v.getPropertyPath().toString(), "mensaje", v.getMessage()))
                .toList());
        return pd;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail inesperado(Exception ex) {
        log.error("Error no controlado", ex);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "error-interno",
                "Ocurrió un error inesperado. Si persiste, comuníquese con soporte.");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var pd = problema(HttpStatus.BAD_REQUEST, "datos-invalidos", "Los datos enviados no son válidos.");
        List<Map<String, String>> errores = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> Map.of("campo", e.getField(), "mensaje", String.valueOf(e.getDefaultMessage())))
                .toList();
        pd.setProperty("errores", errores);
        return ResponseEntity.badRequest().body(pd);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, "cuerpo-invalido",
                "El cuerpo de la solicitud no es un JSON válido o tiene valores de tipo incorrecto."));
    }

    public static ProblemDetail problema(HttpStatusCode estado, String codigo, String detalle) {
        var pd = ProblemDetail.forStatusAndDetail(estado, detalle);
        pd.setType(URI.create(BASE_TIPO + codigo));
        pd.setTitle(tituloPara(estado));
        return pd;
    }

    private static String tituloPara(HttpStatusCode estado) {
        return switch (estado.value()) {
            case 400 -> "Solicitud inválida";
            case 401 -> "No autenticado";
            case 403 -> "Acceso denegado";
            case 404 -> "No encontrado";
            case 409 -> "Conflicto";
            case 422 -> "Regla de negocio incumplida";
            case 429 -> "Demasiadas solicitudes";
            default -> "Error";
        };
    }
}
