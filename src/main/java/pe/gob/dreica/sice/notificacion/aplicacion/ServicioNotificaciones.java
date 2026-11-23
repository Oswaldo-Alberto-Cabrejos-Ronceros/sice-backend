package pe.gob.dreica.sice.notificacion.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.config.ConfigReloj;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.hash.Hashes;
import pe.gob.dreica.sice.identidad.DirectorioUsuarios;
import pe.gob.dreica.sice.integracion.ServicioCorreo;
import pe.gob.dreica.sice.integracion.ServicioSms;
import pe.gob.dreica.sice.notificacion.Canal;
import pe.gob.dreica.sice.notificacion.EventosNotificacion;
import pe.gob.dreica.sice.notificacion.dominio.Notificacion;
import pe.gob.dreica.sice.notificacion.dominio.PlantillaNotificacion;
import pe.gob.dreica.sice.notificacion.dominio.RepositorioNotificaciones;
import pe.gob.dreica.sice.notificacion.dominio.RepositorioPlantillas;

@Service
public class ServicioNotificaciones {

    private static final java.time.format.DateTimeFormatter FECHA = java.time.format.DateTimeFormatter
            .ofPattern("dd/MM/yyyy HH:mm").withZone(ConfigReloj.ZONA_LIMA);
    private static final int MAXIMO_SMS = 160;

    private final RepositorioNotificaciones notificaciones;
    private final RepositorioPlantillas plantillas;
    private final DirectorioUsuarios usuarios;
    private final ServicioCorreo correo;
    private final ServicioSms sms;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;
    private final String urlPortal;

    public ServicioNotificaciones(RepositorioNotificaciones notificaciones, RepositorioPlantillas plantillas,
            DirectorioUsuarios usuarios, ServicioCorreo correo, ServicioSms sms, ApplicationEventPublisher eventos, Clock reloj,
            @Value("${sice.portal.url-base:http://localhost:4200}") String urlPortal) {
        this.notificaciones = notificaciones;
        this.plantillas = plantillas;
        this.usuarios = usuarios;
        this.correo = correo;
        this.sms = sms;
        this.eventos = eventos;
        this.reloj = reloj;
        this.urlPortal = urlPortal;
    }

    /** Plantilla específica del trámite, si no la general del evento; vacío si el evento no se notifica. */
    public Optional<PlantillaNotificacion> plantilla(String tipoTramite, String evento) {
        return plantillas.findFirstByTipoTramiteAndEventoAndActivaTrue(tipoTramite, evento)
                .or(() -> plantillas.findFirstByTipoTramiteIsNullAndEventoAndActivaTrue(evento));
    }

    @Transactional
    public void notificarConPlantilla(PlantillaNotificacion plantilla, UUID destinatarioId, UUID expedienteId,
            Map<String, String> variables) {
        var destinatario = usuarios.porId(destinatarioId);
        if (destinatario.isEmpty() || plantilla.isSilenciada()) {
            return;
        }
        Map<String, String> v = new HashMap<>(variables);
        v.put("nombre", destinatario.get().nombreCompleto());
        if (expedienteId != null) {
            v.putIfAbsent("enlace", urlPortal + "/expedientes/" + expedienteId);
        }
        notificar(destinatarioId, expedienteId, plantilla.getEvento(), plantilla.asunto(v), plantilla.cuerpo(v),
                plantilla.canalesConfigurados());
    }

    /** Deposita en la casilla y envía por correo y SMS si el destinatario tiene esos datos de contacto. */
    @Transactional
    public Notificacion notificar(UUID destinatarioId, UUID expedienteId, String tipo, String asunto, String cuerpo,
            Set<Canal> canales) {
        var destinatario = usuarios.porId(destinatarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", destinatarioId));
        Instant ahora = ahora();
        var casilla = notificaciones.save(new Notificacion(destinatarioId, Canal.CASILLA, null, tipo, asunto, cuerpo, expedienteId, ahora));
        if (canales.contains(Canal.CORREO) && destinatario.correo() != null) {
            despachar(notificaciones.save(new Notificacion(destinatarioId, Canal.CORREO, destinatario.correo(), tipo, asunto,
                    cuerpo, expedienteId, ahora)));
        }
        if (canales.contains(Canal.SMS) && destinatario.celular() != null) {
            String texto = ("SICE-DREI: " + asunto);
            despachar(notificaciones.save(new Notificacion(destinatarioId, Canal.SMS, destinatario.celular(), tipo,
                    texto.length() > MAXIMO_SMS ? texto.substring(0, MAXIMO_SMS) : texto, texto, expedienteId, ahora)));
        }
        String usados = canales.stream().filter(c -> c == Canal.CASILLA || contacto(destinatario, c))
                .map(Enum::name).sorted().collect(Collectors.joining(","));
        eventos.publishEvent(new EventosNotificacion.NotificacionDepositada(casilla.getId(), destinatarioId, expedienteId, tipo,
                usados, Hashes.sha256(asunto + "\n" + cuerpo)));
        return casilla;
    }

    private static boolean contacto(DirectorioUsuarios.ResumenUsuario u, Canal c) {
        return (c == Canal.CORREO && u.correo() != null) || (c == Canal.SMS && u.celular() != null);
    }

    /** Un fallo del proveedor no revierte la notificación: queda FALLIDA y se reintenta. */
    void despachar(Notificacion n) {
        try {
            if (n.getCanal() == Canal.CORREO) {
                correo.enviar(n.getDireccion(), n.getAsunto(), n.getCuerpo() + pie(n));
            } else if (n.getCanal() == Canal.SMS) {
                sms.enviar(n.getDireccion(), n.getAsunto());
            }
            n.registrarEnvio(ahora());
        } catch (RuntimeException e) {
            n.registrarFallo(e.getMessage());
        }
    }

    private String pie(Notificacion n) {
        return "\n\n--\nEste aviso también está en su casilla electrónica de SICE-DREI (" + urlPortal + "/casilla).\n"
                + "Dirección Regional de Educación de Ica. No responda este correo.";
    }

    @Transactional
    public int reintentarFallidas() {
        List<Notificacion> fallidas = notificaciones.findByEstadoAndIntentosLessThan(Notificacion.Estado.FALLIDA, 3);
        fallidas.forEach(this::despachar);
        return fallidas.size();
    }

    // ------------------------------------------------------------ casilla

    @Transactional(readOnly = true)
    public Page<Notificacion> casilla(UUID usuarioId, boolean soloNoLeidas, Pageable pagina) {
        return soloNoLeidas
                ? notificaciones.findByDestinatarioIdAndCanalAndLeidaEnIsNullOrderByCreadaEnDesc(usuarioId, Canal.CASILLA, pagina)
                : notificaciones.findByDestinatarioIdAndCanalOrderByCreadaEnDesc(usuarioId, Canal.CASILLA, pagina);
    }

    @Transactional(readOnly = true)
    public long noLeidas(UUID usuarioId) {
        return notificaciones.countByDestinatarioIdAndCanalAndLeidaEnIsNull(usuarioId, Canal.CASILLA);
    }

    @Transactional
    public Notificacion marcarLeida(UUID usuarioId, UUID notificacionId) {
        var n = notificaciones.findByIdAndDestinatarioId(notificacionId, usuarioId)
                .filter(x -> x.getCanal() == Canal.CASILLA)
                .orElseThrow(() -> new RecursoNoEncontradoException("Notificación", notificacionId));
        if (n.marcarLeida(ahora())) {
            eventos.publishEvent(new EventosNotificacion.NotificacionLeida(n.getId(), usuarioId, n.getExpedienteId()));
        }
        return n;
    }

    @Transactional
    public int marcarTodasLeidas(UUID usuarioId) {
        var pendientes = notificaciones.noLeidas(usuarioId, Canal.CASILLA);
        pendientes.forEach(n -> marcarLeida(usuarioId, n.getId()));
        return pendientes.size();
    }

    String fecha(Instant instante) {
        return instante == null ? "" : FECHA.format(instante);
    }

    private Instant ahora() {
        return reloj.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
