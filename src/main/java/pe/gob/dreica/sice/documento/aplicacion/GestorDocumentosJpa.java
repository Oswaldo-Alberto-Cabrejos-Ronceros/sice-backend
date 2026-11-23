package pe.gob.dreica.sice.documento.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.unit.DataSize;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.hash.Hashes;
import pe.gob.dreica.sice.documento.DocumentoCargado;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.documento.dominio.AlmacenArchivos;
import pe.gob.dreica.sice.documento.dominio.Documento;
import pe.gob.dreica.sice.documento.dominio.RepositorioDocumentos;
import pe.gob.dreica.sice.documento.dominio.ValidadorPdf;
import pe.gob.dreica.sice.documento.dominio.VersionDocumento;

@Service
class GestorDocumentosJpa implements GestorDocumentos {

    private final RepositorioDocumentos documentos;
    private final AlmacenArchivos almacen;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;
    private final long tamanoMaximo;

    GestorDocumentosJpa(RepositorioDocumentos documentos, AlmacenArchivos almacen, ApplicationEventPublisher eventos,
            Clock reloj, @Value("${sice.archivos.tamano-maximo:10MB}") DataSize tamanoMaximo) {
        this.documentos = documentos;
        this.almacen = almacen;
        this.eventos = eventos;
        this.reloj = reloj;
        this.tamanoMaximo = tamanoMaximo.toBytes();
    }

    @Override
    @Transactional
    public VersionRegistrada registrarVersion(UUID expedienteId, String requisitoCodigo, String nombreArchivo,
            byte[] contenido, UUID actorId) {
        return registrar(expedienteId, requisitoCodigo, nombreArchivo, contenido, actorId, false);
    }

    @Override
    @Transactional
    public VersionRegistrada registrarGenerado(UUID expedienteId, String tipo, String nombreArchivo, byte[] contenido,
            UUID actorId) {
        return registrar(expedienteId, tipo, nombreArchivo, contenido, actorId, true);
    }

    private VersionRegistrada registrar(UUID expedienteId, String codigo, String nombreArchivo, byte[] contenido,
            UUID actorId, boolean generado) {
        ValidadorPdf.validar(contenido, tamanoMaximo);
        Instant ahora = reloj.instant().truncatedTo(ChronoUnit.MICROS);
        String sha256 = Hashes.sha256(contenido);
        String ruta = almacen.guardar(contenido);
        // Los documentos generados (cargos, actas) siempre crean un documento nuevo; los cargados versionan el requisito.
        Documento documento = generado ? null
                : documentos.findByExpedienteIdAndRequisitoCodigo(expedienteId, codigo).orElse(null);
        if (documento == null) {
            documento = new Documento(expedienteId, codigo, generado, ahora);
        }
        VersionDocumento version = documento.agregarVersion(ValidadorPdf.normalizarNombre(nombreArchivo),
                contenido.length, sha256, ruta, actorId, ahora);
        documentos.save(documento);
        List<UUID> duplicados = generado ? List.of() : documentos.expedientesConHash(sha256, expedienteId);
        eventos.publishEvent(new DocumentoCargado(version.getId(), expedienteId, codigo, version.getNumero(),
                sha256, contenido.length, generado, actorId));
        return new VersionRegistrada(documento.getId(), version.getId(), version.getNumero(), sha256,
                contenido.length, ahora, duplicados);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentoResumen> listar(UUID expedienteId) {
        return documentos.findByExpedienteIdOrderByCreadoEn(expedienteId).stream()
                .map(d -> new DocumentoResumen(d.getId(), d.getRequisitoCodigo(), d.isGenerado(),
                        d.getVersiones().stream()
                                .map(v -> new VersionResumen(v.getId(), v.getNumero(), v.getNombreArchivo(),
                                        v.getTamano(), v.getSha256(), v.getCargadoPor(), v.getCargadoEn()))
                                .toList()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ContenidoDocumento contenido(UUID expedienteId, UUID versionId) {
        VersionDocumento v = documentos.buscarVersion(expedienteId, versionId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Documento", versionId));
        return new ContenidoDocumento(v.getNombreArchivo(), v.getSha256(), almacen.leer(v.getRuta()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, List<UUID>> duplicados(UUID expedienteId) {
        Map<String, List<UUID>> resultado = new HashMap<>();
        for (Documento d : documentos.findByExpedienteIdOrderByCreadoEn(expedienteId)) {
            if (d.isGenerado() || d.getVersiones().isEmpty()) {
                continue;
            }
            List<UUID> otros = documentos.expedientesConHash(d.getVersiones().getFirst().getSha256(), expedienteId);
            if (!otros.isEmpty()) {
                resultado.put(d.getRequisitoCodigo(), otros);
            }
        }
        return resultado;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> requisitosConDocumento(UUID expedienteId) {
        return documentos.findByExpedienteIdOrderByCreadoEn(expedienteId).stream()
                .filter(d -> !d.isGenerado() && d.getVersionVigente() > 0)
                .map(Documento::getRequisitoCodigo)
                .collect(Collectors.toUnmodifiableSet());
    }
}
