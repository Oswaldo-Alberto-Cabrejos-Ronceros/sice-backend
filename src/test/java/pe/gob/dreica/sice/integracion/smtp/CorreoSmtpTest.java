package pe.gob.dreica.sice.integracion.smtp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Properties;

import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

class CorreoSmtpTest {

    @Test
    @SuppressWarnings("unchecked")
    void enviaConRemitenteConNombreYTildesEnUtf8() throws Exception {
        JavaMailSender smtp = mock(JavaMailSender.class);
        when(smtp.createMimeMessage()).thenAnswer(i -> new MimeMessage(Session.getInstance(new Properties())));
        ObjectProvider<JavaMailSender> proveedor = mock(ObjectProvider.class);
        when(proveedor.getIfAvailable()).thenReturn(smtp);

        new CorreoSmtp(proveedor, "notificaciones@dreica.gob.pe", "SICE-DREI · DRE Ica")
                .enviar("docente@correo.pe", "Su turno de adjudicación empezó", "Ingrese a la sala.");

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(smtp).send(captor.capture());
        MimeMessage m = captor.getValue();
        var desde = (InternetAddress) m.getFrom()[0];
        assertThat(desde.getAddress()).isEqualTo("notificaciones@dreica.gob.pe");
        assertThat(desde.getPersonal()).isEqualTo("SICE-DREI · DRE Ica");
        assertThat(m.getAllRecipients()[0].toString()).isEqualTo("docente@correo.pe");
        assertThat(m.getSubject()).isEqualTo("Su turno de adjudicación empezó");
        assertThat(m.getContent()).isEqualTo("Ingrese a la sala.");
    }

    @Test
    @SuppressWarnings("unchecked")
    void sinServidorSmtpSoloSimulaYLoDice() {
        ObjectProvider<JavaMailSender> vacio = mock(ObjectProvider.class);
        var correo = new CorreoSmtp(vacio, "a@b.pe", "SICE");
        correo.enviar("x@y.pe", "Asunto", "Cuerpo");
        assertThat(correo.modo()).startsWith("simulado");

        ObjectProvider<JavaMailSender> real = mock(ObjectProvider.class);
        var impl = new JavaMailSenderImpl();
        impl.setHost("smtp.gmail.com");
        impl.setPort(587);
        when(real.getIfAvailable()).thenReturn(impl);
        assertThat(new CorreoSmtp(real, "a@b.pe", "SICE").modo()).isEqualTo("SMTP smtp.gmail.com:587");
        verify(vacio, org.mockito.Mockito.atLeastOnce()).getIfAvailable();
    }
}
