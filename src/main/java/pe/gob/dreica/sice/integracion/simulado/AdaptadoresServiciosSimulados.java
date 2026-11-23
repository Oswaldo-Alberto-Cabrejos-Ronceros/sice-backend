package pe.gob.dreica.sice.integracion.simulado;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.compartido.hash.Hashes;
import pe.gob.dreica.sice.integracion.Coordenada;
import pe.gob.dreica.sice.integracion.ServicioEscalafon;
import pe.gob.dreica.sice.integracion.ServicioFirmaDigital;
import pe.gob.dreica.sice.integracion.ServicioFirmaElectronica;
import pe.gob.dreica.sice.integracion.ServicioSms;
import pe.gob.dreica.sice.integracion.ServicioTraslado;

final class AdaptadoresServiciosSimulados {

    private AdaptadoresServiciosSimulados() {
    }

    /** No envía SMS: registra el mensaje en el log y guarda los últimos 100 en memoria. */
    @Component
    static class SmsSimulado implements ServicioSms {

        private static final Logger log = LoggerFactory.getLogger(SmsSimulado.class);
        private final Deque<String> enviados = new ArrayDeque<>();

        @Override
        public synchronized void enviar(String celular, String mensaje) {
            log.info("[SMS simulado] a {}: {}", enmascarar(celular), mensaje.replaceAll("\\d{6}", "******"));
            enviados.addFirst(celular + " | " + mensaje);
            while (enviados.size() > 100) {
                enviados.removeLast();
            }
        }

        synchronized List<String> ultimos() {
            return List.copyOf(enviados);
        }
    }

    /** OTP de 6 dígitos válido 5 minutos y 3 intentos. Solo se guarda su hash. */
    @Component
    static class FirmaElectronicaSimulada implements ServicioFirmaElectronica {

        private static final Duration VIGENCIA = Duration.ofMinutes(5);
        private final Map<String, Pendiente> pendientes = new ConcurrentHashMap<>();
        private final SecureRandom aleatorio = new SecureRandom();
        private final ServicioSms sms;
        private final PropiedadesSimulacion propiedades;
        private final Clock reloj;

        FirmaElectronicaSimulada(ServicioSms sms, PropiedadesSimulacion propiedades, Clock reloj) {
            this.sms = sms;
            this.propiedades = propiedades;
            this.reloj = reloj;
        }

        private record Pendiente(String hash, Instant expiraEn, int intentos) {
        }

        @Override
        public SolicitudCodigo solicitarCodigo(UUID usuarioId, String celular, String proposito) {
            String codigo = "%06d".formatted(aleatorio.nextInt(1_000_000));
            Instant expira = reloj.instant().plus(VIGENCIA);
            pendientes.put(clave(usuarioId, proposito), new Pendiente(Hashes.sha256(codigo), expira, 0));
            sms.enviar(celular, "SICE-DREI: su codigo de firma es " + codigo + ". Vence en 5 minutos. No lo comparta.");
            return new SolicitudCodigo(enmascarar(celular), expira, propiedades.mostrarCodigo() ? codigo : null);
        }

        @Override
        public boolean validar(UUID usuarioId, String proposito, String codigo) {
            String clave = clave(usuarioId, proposito);
            Pendiente p = pendientes.get(clave);
            if (p == null || p.expiraEn().isBefore(reloj.instant()) || p.intentos() >= 3) {
                pendientes.remove(clave);
                return false;
            }
            if (codigo != null && Hashes.sha256(codigo.trim()).equals(p.hash())) {
                pendientes.remove(clave);
                return true;
            }
            pendientes.put(clave, new Pendiente(p.hash(), p.expiraEn(), p.intentos() + 1));
            return false;
        }

        private static String clave(UUID usuarioId, String proposito) {
            return usuarioId + "|" + proposito;
        }
    }

    @Component
    static class FirmaDigitalSimulada implements ServicioFirmaDigital {

        private final Clock reloj;

        FirmaDigitalSimulada(Clock reloj) {
            this.reloj = reloj;
        }

        @Override
        public FirmaDigital firmar(byte[] documento, String firmanteNombre, String firmanteDni, String cargo) {
            String serie = HexFormat.of().formatHex(Hashes.digest().digest(("CERT-" + firmanteDni).getBytes())).substring(0, 20);
            return new FirmaDigital(serie.toUpperCase(), "ECEP-SIMULADA (no válida legalmente)", "SHA256withRSA",
                    Hashes.sha256(documento), reloj.instant(), true);
        }
    }

    /** Distancia geodésica a una velocidad promedio (urbano 28 km/h, rural 40 km/h) más 5 min de espera. */
    @Component
    static class TrasladoSimulado implements ServicioTraslado {

        @Override
        public int minutos(Coordenada origen, Coordenada destino, boolean destinoRural) {
            double km = distanciaKm(origen, destino) * 1.3;
            double velocidad = destinoRural ? 40 : 28;
            return (int) Math.round(km / velocidad * 60) + 5;
        }

        static double distanciaKm(Coordenada a, Coordenada b) {
            double r = 6371;
            double dLat = Math.toRadians(b.latitud() - a.latitud());
            double dLon = Math.toRadians(b.longitud() - a.longitud());
            double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                    + Math.cos(Math.toRadians(a.latitud())) * Math.cos(Math.toRadians(b.latitud()))
                    * Math.sin(dLon / 2) * Math.sin(dLon / 2);
            return 2 * r * Math.asin(Math.sqrt(h));
        }
    }

    @Component
    static class EscalafonSimulado implements ServicioEscalafon {

        @Override
        public String registrarNombramiento(String dni, String codigoPlaza, String codigoModular,
                String numeroResolucion, LocalDate fechaInicio) {
            return "ESC-" + dni + "-" + fechaInicio.getYear();
        }
    }

    static String enmascarar(String celular) {
        return celular == null || celular.length() < 3 ? "***" : "******" + celular.substring(celular.length() - 3);
    }
}
