package pe.gob.dreica.sice.tramite.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.config.ConfigReloj;
import pe.gob.dreica.sice.compartido.pdf.GeneradorPdf;
import pe.gob.dreica.sice.compartido.qr.GeneradorQr;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.identidad.DirectorioUsuarios;
import pe.gob.dreica.sice.tramite.EventosTramite;
import pe.gob.dreica.sice.tramite.dominio.CargoElectronico;
import pe.gob.dreica.sice.tramite.dominio.Expediente;
import pe.gob.dreica.sice.tramite.dominio.RepositorioCargos;
import pe.gob.dreica.sice.tramite.dominio.RepositorioExpedientes;

/** Cargo electrónico: constancia de recepción con número, sello de tiempo, hashes de documentos y QR. */
@Service
public class ServicioCargos {

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")
            .withZone(ConfigReloj.ZONA_LIMA);

    private final RepositorioCargos cargos;
    private final RepositorioExpedientes expedientes;
    private final GestorDocumentos documentos;
    private final DirectorioUsuarios directorio;
    private final GeneradorPdf pdf;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;
    private final String urlConsulta;

    public ServicioCargos(RepositorioCargos cargos, RepositorioExpedientes expedientes, GestorDocumentos documentos,
            DirectorioUsuarios directorio, GeneradorPdf pdf, ApplicationEventPublisher eventos, Clock reloj,
            @Value("${sice.portal.url-consulta}") String urlConsulta) {
        this.cargos = cargos;
        this.expedientes = expedientes;
        this.documentos = documentos;
        this.directorio = directorio;
        this.pdf = pdf;
        this.eventos = eventos;
        this.reloj = reloj;
        this.urlConsulta = urlConsulta;
    }

    @Transactional
    public CargoElectronico emitir(Expediente e, String motivo) {
        Instant ahora = reloj.instant().truncatedTo(ChronoUnit.MICROS);
        int anio = ahora.atZone(ConfigReloj.ZONA_LIMA).getYear();
        String numero = "CARGO-%d-%06d".formatted(anio, expedientes.siguienteNumeroCargo());
        UUID actor = ContextoSeguridad.idActualONulo();

        List<Map<String, Object>> docs = documentos.listar(e.getId()).stream()
                .filter(d -> !d.generado() && !d.versiones().isEmpty())
                .map(d -> {
                    var v = d.versiones().getFirst();
                    Map<String, Object> fila = new HashMap<>();
                    fila.put("requisito", d.requisitoCodigo());
                    fila.put("nombre", v.nombreArchivo());
                    fila.put("version", v.numero());
                    fila.put("sha256", v.sha256());
                    return fila;
                })
                .toList();
        String enlace = urlConsulta + "?codigo=" + e.getCodigo();
        Map<String, Object> variables = new HashMap<>();
        variables.put("numero", numero);
        variables.put("fecha", FORMATO.format(ahora));
        variables.put("expediente", e.getCodigo());
        variables.put("tipoTramite", e.getTipoTramite().getNombre());
        variables.put("asunto", e.getAsunto());
        variables.put("estado", e.getEstado().getNombre());
        variables.put("motivo", motivo);
        variables.put("solicitante", directorio.porId(e.getSolicitanteId())
                .map(DirectorioUsuarios.ResumenUsuario::nombreCompleto).orElse("-"));
        variables.put("emisor", actor == null ? "Sistema SICE-DREI"
                : directorio.porId(actor).map(DirectorioUsuarios.ResumenUsuario::nombreCompleto).orElse("-"));
        variables.put("documentos", docs);
        variables.put("enlace", enlace);
        variables.put("qr", GeneradorQr.dataUri(enlace, 220));

        byte[] contenido = pdf.generar("cargo", variables);
        var version = documentos.registrarGenerado(e.getId(), "CARGO", numero + ".pdf", contenido, actor);
        var cargo = cargos.save(new CargoElectronico(e.getId(), numero, motivo, ahora, actor, version.versionId(),
                version.sha256()));
        eventos.publishEvent(new EventosTramite.CargoEmitido(e.getId(), e.getCodigo(), numero, version.sha256(), actor));
        return cargo;
    }

    @Transactional(readOnly = true)
    public List<CargoElectronico> listar(UUID expedienteId) {
        return cargos.findByExpedienteIdOrderByEmitidoEnAsc(expedienteId);
    }
}
