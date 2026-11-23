package pe.gob.dreica.sice.notificacion.dominio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Evita repetir el mismo recordatorio: uno por expediente, estado, vencimiento y tipo (por vencer / vencido). */
@Entity
@Table(name = "recordatorio_enviado")
public class RecordatorioEnviado {

    @Id
    private UUID id;
    private UUID expedienteId;
    private String estado;
    private Instant venceEn;
    private String tipo;
    private Instant enviadoEn;

    protected RecordatorioEnviado() {
    }

    public RecordatorioEnviado(UUID expedienteId, String estado, Instant venceEn, String tipo, Instant enviadoEn) {
        this.id = UUID.randomUUID();
        this.expedienteId = expedienteId;
        this.estado = estado;
        this.venceEn = venceEn;
        this.tipo = tipo;
        this.enviadoEn = enviadoEn;
    }
}
