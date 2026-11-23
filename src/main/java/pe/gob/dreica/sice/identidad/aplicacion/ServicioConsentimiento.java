package pe.gob.dreica.sice.identidad.aplicacion;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.hash.Hashes;
import pe.gob.dreica.sice.identidad.EventosIdentidad;
import pe.gob.dreica.sice.identidad.RegistroConsentimientos;
import pe.gob.dreica.sice.identidad.dominio.Consentimiento;
import pe.gob.dreica.sice.identidad.dominio.RepositorioConsentimientos;

@Service
public class ServicioConsentimiento implements RegistroConsentimientos {

    private final RepositorioConsentimientos repositorio;
    private final TextosConsentimiento textos;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;

    public ServicioConsentimiento(RepositorioConsentimientos repositorio, TextosConsentimiento textos,
            ApplicationEventPublisher eventos, Clock reloj) {
        this.repositorio = repositorio;
        this.textos = textos;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    public TextosConsentimiento.Texto texto(String finalidad) {
        return textos.buscar(finalidad);
    }

    @Transactional(readOnly = true)
    public List<Consentimiento> propios(UUID usuarioId) {
        return repositorio.findByUsuarioIdOrderByOtorgadoEnDesc(usuarioId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean tieneVigente(UUID usuarioId, String finalidad) {
        return repositorio.findFirstByUsuarioIdAndFinalidadAndRevocadoEnIsNull(usuarioId, finalidad).isPresent();
    }

    /** Idempotente: si ya hay un consentimiento vigente para la finalidad, lo devuelve. */
    @Transactional
    public Consentimiento otorgar(UUID usuarioId, String finalidad, String version, String ip) {
        var texto = textos.buscar(finalidad);
        if (!texto.version().equals(version)) {
            throw new ReglaNegocioException("version-consentimiento",
                    "El texto de consentimiento cambió. Vuelva a leerlo antes de aceptar.");
        }
        var existente = repositorio.findFirstByUsuarioIdAndFinalidadAndRevocadoEnIsNull(usuarioId, finalidad);
        if (existente.isPresent()) {
            return existente.get();
        }
        var consentimiento = repositorio.save(new Consentimiento(usuarioId, finalidad, texto.version(),
                Hashes.sha256(texto.contenido()), reloj.instant(), ip));
        eventos.publishEvent(new EventosIdentidad.ConsentimientoRegistrado(consentimiento.getId(), usuarioId,
                finalidad, texto.version(), true));
        return consentimiento;
    }

    @Transactional
    public Consentimiento revocar(UUID usuarioId, UUID consentimientoId) {
        var consentimiento = repositorio.findById(consentimientoId)
                .filter(c -> c.getUsuarioId().equals(usuarioId))
                .orElseThrow(() -> new RecursoNoEncontradoException("Consentimiento", consentimientoId));
        consentimiento.revocar(reloj.instant());
        eventos.publishEvent(new EventosIdentidad.ConsentimientoRegistrado(consentimiento.getId(), usuarioId,
                consentimiento.getFinalidad(), consentimiento.getVersionTexto(), false));
        return consentimiento;
    }

    @ConfigurationProperties("sice.consentimiento")
    public record TextosConsentimiento(List<Texto> textos) {

        public Texto buscar(String finalidad) {
            return textos.stream().filter(t -> t.finalidad().equals(finalidad)).findFirst()
                    .orElseThrow(() -> new RecursoNoEncontradoException("Finalidad de consentimiento", finalidad));
        }

        public record Texto(String finalidad, String version, String titulo, String contenido) {
        }
    }
}
