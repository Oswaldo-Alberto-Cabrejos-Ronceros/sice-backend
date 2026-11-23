package pe.gob.dreica.sice.auditoria.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.auditoria.dominio.CalculadoraHash;
import pe.gob.dreica.sice.auditoria.dominio.EventoAuditoria;
import pe.gob.dreica.sice.auditoria.dominio.RepositorioEventos;
import pe.gob.dreica.sice.compartido.evento.EventoAuditable;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;

@Service
public class VerificadorCadena {

    private static final int LOTE = 1000;

    private final RepositorioEventos eventos;
    private final ServicioBitacora bitacora;
    private final Clock reloj;

    public VerificadorCadena(RepositorioEventos eventos, ServicioBitacora bitacora, Clock reloj) {
        this.eventos = eventos;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    /** Recorre toda la cadena y registra la propia verificación como un nuevo eslabón. */
    @Transactional
    public ResultadoVerificacion verificar() {
        ResultadoVerificacion resultado = recorrer();
        bitacora.registrar(new VerificacionRealizada(resultado, ContextoSeguridad.idActualONulo()));
        return resultado;
    }

    @Transactional(readOnly = true)
    public ResultadoVerificacion recorrer() {
        long esperada = 1;
        String hashPrevio = CalculadoraHash.HASH_GENESIS;
        long verificados = 0;
        Slice<EventoAuditoria> lote = eventos.findBySecuenciaGreaterThanOrderBySecuenciaAsc(0, PageRequest.ofSize(LOTE));
        while (true) {
            for (EventoAuditoria e : lote) {
                String motivo = null;
                if (e.getSecuencia() != esperada) {
                    motivo = "Falta el eslabón " + esperada + " (se encontró " + e.getSecuencia() + ")";
                } else if (!e.getHashPrevio().equals(hashPrevio)) {
                    motivo = "El hash previo no coincide con el hash del eslabón anterior";
                } else if (!CalculadoraHash.calcular(e).equals(e.getHash())) {
                    motivo = "El contenido del eslabón fue alterado (el hash recalculado no coincide)";
                }
                if (motivo != null) {
                    return new ResultadoVerificacion(false, verificados, e.getSecuencia(), motivo, reloj.instant());
                }
                verificados++;
                esperada++;
                hashPrevio = e.getHash();
            }
            if (!lote.hasNext()) {
                break;
            }
            lote = eventos.findBySecuenciaGreaterThanOrderBySecuenciaAsc(esperada - 1, PageRequest.ofSize(LOTE));
        }
        return new ResultadoVerificacion(true, verificados, null, null, reloj.instant());
    }

    public record ResultadoVerificacion(boolean integra, long eventosVerificados, Long primerEslabonRoto,
            String motivo, Instant verificadoEn) {
    }

    record VerificacionRealizada(ResultadoVerificacion resultado, UUID actorId) implements EventoAuditable {
        public String accion() { return "VERIFICACION_CADENA"; }
        public String tipoRecurso() { return "BITACORA"; }
        public String recursoId() { return "cadena"; }
        public Map<String, Object> datos() {
            return Map.of("integra", resultado.integra(), "verificados", resultado.eventosVerificados(),
                    "primerEslabonRoto", resultado.primerEslabonRoto() == null ? "" : resultado.primerEslabonRoto());
        }
    }
}
