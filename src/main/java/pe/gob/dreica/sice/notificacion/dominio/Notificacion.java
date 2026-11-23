package pe.gob.dreica.sice.notificacion.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pe.gob.dreica.sice.notificacion.Canal;

/** Un envío por canal. La fila de casilla es la notificación electrónica; correo y SMS son avisos de cortesía. */
@Entity
@Table(name = "notificacion")
public class Notificacion {

    public enum Estado { PENDIENTE, ENVIADA, FALLIDA }

    @Id
    private UUID id;
    private UUID destinatarioId;
    @Enumerated(EnumType.STRING)
    private Canal canal;
    private String direccion;
    private String tipo;
    private String asunto;
    private String cuerpo;
    private UUID expedienteId;
    private Instant creadaEn;
    @Enumerated(EnumType.STRING)
    private Estado estado;
    private Instant enviadaEn;
    private int intentos;
    private String error;
    private Instant leidaEn;

    protected Notificacion() {
    }

    public Notificacion(UUID destinatarioId, Canal canal, String direccion, String tipo, String asunto, String cuerpo,
            UUID expedienteId, Instant ahora) {
        this.id = UUID.randomUUID();
        this.destinatarioId = destinatarioId;
        this.canal = canal;
        this.direccion = direccion;
        this.tipo = tipo;
        this.asunto = asunto;
        this.cuerpo = cuerpo;
        this.expedienteId = expedienteId;
        this.creadaEn = ahora;
        this.estado = canal == Canal.CASILLA ? Estado.ENVIADA : Estado.PENDIENTE;
        this.enviadaEn = canal == Canal.CASILLA ? ahora : null;
    }

    public void registrarEnvio(Instant ahora) {
        this.intentos++;
        this.estado = Estado.ENVIADA;
        this.enviadaEn = ahora;
        this.error = null;
    }

    public void registrarFallo(String error) {
        this.intentos++;
        this.estado = Estado.FALLIDA;
        this.error = error == null ? "Error desconocido" : error.substring(0, Math.min(500, error.length()));
    }

    /** Devuelve verdadero si esta es la primera lectura (acuse). */
    public boolean marcarLeida(Instant ahora) {
        if (leidaEn != null) {
            return false;
        }
        leidaEn = ahora;
        return true;
    }

    public UUID getId() { return id; }
    public UUID getDestinatarioId() { return destinatarioId; }
    public Canal getCanal() { return canal; }
    public String getDireccion() { return direccion; }
    public String getTipo() { return tipo; }
    public String getAsunto() { return asunto; }
    public String getCuerpo() { return cuerpo; }
    public UUID getExpedienteId() { return expedienteId; }
    public Instant getCreadaEn() { return creadaEn; }
    public Estado getEstado() { return estado; }
    public Instant getEnviadaEn() { return enviadaEn; }
    public int getIntentos() { return intentos; }
    public String getError() { return error; }
    public Instant getLeidaEn() { return leidaEn; }
}
