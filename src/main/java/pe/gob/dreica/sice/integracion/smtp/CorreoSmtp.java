package pe.gob.dreica.sice.integracion.smtp;

import java.io.UnsupportedEncodingException;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.integracion.ServicioCorreo;

/**
 * Envía correos reales por SMTP (Gmail, Outlook, Amazon SES, Brevo… o Mailpit en desarrollo) con el
 * JavaMailSender de Spring Boot, que existe cuando se define {@code spring.mail.host}. Sin SMTP configurado,
 * registra el correo en el log como simulación. Solo texto plano: sin HTML no hay riesgo de inyectar marcado
 * con datos del usuario.
 */
@Component
class CorreoSmtp implements ServicioCorreo {

    private static final Logger log = LoggerFactory.getLogger(CorreoSmtp.class);
    private final ObjectProvider<JavaMailSender> remitente;
    private final String desde;
    private final String nombre;

    CorreoSmtp(ObjectProvider<JavaMailSender> remitente,
            @Value("${sice.notificaciones.remitente:no-responder@dreica.gob.pe}") String desde,
            @Value("${sice.notificaciones.remitente-nombre:SICE-DREI · DRE Ica}") String nombre) {
        this.remitente = remitente;
        this.desde = desde;
        this.nombre = nombre;
    }

    @Override
    public void enviar(String destinatario, String asunto, String cuerpoTexto) {
        JavaMailSender smtp = remitente.getIfAvailable();
        if (smtp == null) {
            log.info("[Correo simulado] a {}: {}", destinatario, asunto);
            return;
        }
        var mensaje = smtp.createMimeMessage();
        try {
            var ayudante = new MimeMessageHelper(mensaje, false, "UTF-8");
            ayudante.setFrom(new InternetAddress(desde, nombre, "UTF-8"));
            ayudante.setTo(destinatario);
            ayudante.setSubject(asunto);
            ayudante.setText(cuerpoTexto, false);
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new MailPreparationException("No se pudo preparar el correo", e);
        }
        smtp.send(mensaje);
    }

    @Override
    public String modo() {
        JavaMailSender smtp = remitente.getIfAvailable();
        if (smtp == null) {
            return "simulado (no hay servidor SMTP configurado)";
        }
        return smtp instanceof JavaMailSenderImpl impl ? "SMTP " + impl.getHost() + ":" + impl.getPort() : "SMTP";
    }

    @Override
    public String remitente() {
        return desde;
    }
}
