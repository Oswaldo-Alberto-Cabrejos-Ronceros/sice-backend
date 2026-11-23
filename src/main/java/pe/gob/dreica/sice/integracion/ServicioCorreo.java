package pe.gob.dreica.sice.integracion;

/** Correo electrónico saliente. Con SMTP configurado envía de verdad; sin él, simula el envío en el log. */
public interface ServicioCorreo {

    void enviar(String destinatario, String asunto, String cuerpoTexto);

    /** Cómo se envía hoy, para el panel de administración (p. ej. "SMTP smtp.gmail.com:587" o "simulado"). */
    default String modo() {
        return "simulado";
    }

    /** Dirección que aparece como remitente. */
    default String remitente() {
        return "";
    }
}
