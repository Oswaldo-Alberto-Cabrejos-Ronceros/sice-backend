package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.pdf.GeneradorPdf;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.integracion.ServicioEscalafon;
import pe.gob.dreica.sice.integracion.ServicioFirmaDigital;
import pe.gob.dreica.sice.nombramiento.dominio.Adjudicacion;
import pe.gob.dreica.sice.nombramiento.dominio.Convocatoria;
import pe.gob.dreica.sice.nombramiento.dominio.Plaza;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioAdjudicaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPlazas;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioResoluciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioTomasPosesion;
import pe.gob.dreica.sice.nombramiento.dominio.Resolucion;
import pe.gob.dreica.sice.nombramiento.dominio.TomaPosesion;
import pe.gob.dreica.sice.organizacion.DirectorioUnidades;
import pe.gob.dreica.sice.tramite.MotorTramites;

/** N-17 y N-18: resolución desde plantilla, firma digital del Director, escalafón y toma de posesión (E6). */
@Service
public class ServicioResoluciones {

    private final RepositorioAdjudicaciones adjudicaciones;
    private final RepositorioResoluciones resoluciones;
    private final RepositorioTomasPosesion tomas;
    private final RepositorioPlazas plazas;
    private final GestorDocumentos documentos;
    private final GeneradorPdf pdf;
    private final ServicioFirmaDigital firmaDigital;
    private final ServicioEscalafon escalafon;
    private final ServicioFirmas firmas;
    private final MotorTramites motor;
    private final DirectorioUnidades unidades;
    private final Soporte soporte;

    public ServicioResoluciones(RepositorioAdjudicaciones adjudicaciones, RepositorioResoluciones resoluciones,
            RepositorioTomasPosesion tomas, RepositorioPlazas plazas, GestorDocumentos documentos, GeneradorPdf pdf,
            ServicioFirmaDigital firmaDigital, ServicioEscalafon escalafon, ServicioFirmas firmas, MotorTramites motor,
            DirectorioUnidades unidades, Soporte soporte) {
        this.adjudicaciones = adjudicaciones;
        this.resoluciones = resoluciones;
        this.tomas = tomas;
        this.plazas = plazas;
        this.documentos = documentos;
        this.pdf = pdf;
        this.firmaDigital = firmaDigital;
        this.escalafon = escalafon;
        this.firmas = firmas;
        this.motor = motor;
        this.unidades = unidades;
        this.soporte = soporte;
    }

    @Transactional(readOnly = true)
    public List<Adjudicacion> adjudicacionesConActa(UUID convocatoriaId) {
        return adjudicaciones.findByConvocatoriaIdAndVigenteTrueOrderByAdjudicadaEn(convocatoriaId).stream()
                .filter(a -> a.getActaFirmadaEn() != null).toList();
    }

    public Resolucion resolucionDe(UUID adjudicacionId) {
        return resoluciones.findByAdjudicacionId(adjudicacionId).orElse(null);
    }

    @Transactional
    public Resolucion proyectar(UUID adjudicacionId, UsuarioActual actor) {
        Adjudicacion a = adjudicacion(adjudicacionId);
        if (a.getActaFirmadaEn() == null) {
            throw new ConflictoException("acta-sin-firma", "El acta de adjudicación aún no fue firmada.");
        }
        Postulacion p = soporte.postulacion(a.getPostulacionId());
        Convocatoria c = soporte.convocatoria(p.getConvocatoriaId());
        Resolucion existente = resoluciones.findByAdjudicacionId(adjudicacionId).orElse(null);
        String numero = existente != null ? existente.getNumero()
                : "%06d-%d-DREI".formatted(resoluciones.siguienteNumero(), c.getAnio());
        byte[] contenido = pdf.generar("resolucion-nombramiento", variables(numero, a, p, c, true, null));
        var version = documentos.registrarGenerado(p.getExpedienteId(), Nombramiento.Generado.PROYECTO_RESOLUCION,
                "proyecto-RDR-" + numero + ".pdf", contenido, actor.id());
        Resolucion r;
        if (existente == null) {
            r = resoluciones.save(new Resolucion(adjudicacionId, numero, version.versionId(), actor.id(), soporte.ahora()));
        } else {
            existente.reproyectar(version.versionId(), actor.id(), soporte.ahora());
            r = existente;
        }
        soporte.auditar("RESOLUCION_PROYECTADA", "RESOLUCION", numero, p.getExpedienteId(), Map.of("sha256Proyecto", version.sha256()));
        return r;
    }

    @Transactional
    public Resolucion enviarAFirma(UUID resolucionId) {
        Resolucion r = resolucion(resolucionId);
        r.enviarAFirma();
        soporte.auditar("RESOLUCION_PARA_FIRMA", "RESOLUCION", r.getNumero(), null, Map.of());
        return r;
    }

    @Transactional
    public Resolucion devolver(UUID resolucionId, String motivo) {
        Resolucion r = resolucion(resolucionId);
        r.devolver(motivo);
        soporte.auditar("RESOLUCION_DEVUELTA", "RESOLUCION", r.getNumero(), null, Map.of("motivo", motivo));
        return r;
    }

    /** Firma digital (simulada): se firma el contenido y la constancia de firma se incorpora al PDF publicado. */
    @Transactional
    public Resolucion firmar(UUID resolucionId, UsuarioActual director) {
        Resolucion r = resolucion(resolucionId);
        Adjudicacion a = adjudicacion(r.getAdjudicacionId());
        Postulacion p = soporte.postulacion(a.getPostulacionId());
        Convocatoria c = soporte.convocatoria(p.getConvocatoriaId());
        byte[] contenido = pdf.generar("resolucion-nombramiento", variables(r.getNumero(), a, p, c, false, null));
        var firma = firmaDigital.firmar(contenido, director.nombre(), director.dni(), "Director Regional de Educación");
        byte[] firmado = pdf.generar("resolucion-nombramiento", variables(r.getNumero(), a, p, c, false, Map.of(
                "firmante", director.nombre(), "certificado", firma.certificadoSerie(), "emisor", firma.emisor(),
                "algoritmo", firma.algoritmo(), "hashContenido", firma.sha256Documento(),
                "fecha", Soporte.FECHA_HORA.format(firma.firmadoEn()))));
        var version = documentos.registrarGenerado(p.getExpedienteId(), Nombramiento.Generado.RESOLUCION,
                "RDR-" + r.getNumero() + ".pdf", firmado, director.id());
        r.firmar(version.versionId(), version.sha256(), director.id(), firma.certificadoSerie(), soporte.ahora());
        motor.ejecutarTransicionSistema(p.getExpedienteId(), Nombramiento.Accion.FIRMAR_RESOLUCION,
                "R.D.R. N.° " + r.getNumero(), Map.of("resolucion", r.getNumero(), "sha256", version.sha256(),
                        "certificado", firma.certificadoSerie(), "firmaSimulada", firma.simulada()));
        return r;
    }

    @Transactional
    public Resolucion registrarEscalafon(UUID resolucionId) {
        Resolucion r = resolucion(resolucionId);
        Adjudicacion a = adjudicacion(r.getAdjudicacionId());
        Postulacion p = soporte.postulacion(a.getPostulacionId());
        Plaza plaza = plazas.findById(a.getPlazaId()).orElseThrow();
        String codigo = escalafon.registrarNombramiento(p.getDni(), plaza.getCodigoPlaza(),
                plaza.getInstitucion().getCodigoModular(), r.getNumero(), LocalDate.now(java.time.ZoneId.of("America/Lima")));
        r.registrarEscalafon(codigo, soporte.ahora());
        soporte.auditar("ESCALAFON_REGISTRADO", "RESOLUCION", r.getNumero(), p.getExpedienteId(), Map.of("codigo", codigo));
        return r;
    }

    /** E6: el docente asume funciones y firma el acta de toma de posesión; el expediente se cierra. */
    @Transactional
    public TomaPosesion tomarPosesion(UUID postulacionId, LocalDate fechaAsuncion, String codigo, UsuarioActual actor) {
        Postulacion p = soporte.postulacionPropia(postulacionId, actor);
        Adjudicacion a = adjudicaciones.findByPostulacionIdAndVigenteTrue(p.getId())
                .orElseThrow(() -> new ConflictoException("sin-adjudicacion", "No tiene plaza adjudicada."));
        Resolucion r = resoluciones.findByAdjudicacionId(a.getId())
                .filter(x -> x.getEstado() == Resolucion.Estado.FIRMADA)
                .orElseThrow(() -> new ConflictoException("sin-resolucion", "Su resolución aún no fue firmada."));
        if (r.getEscalafonCodigo() == null) {
            throw new ConflictoException("sin-escalafon", "El Área de Personal aún no lo registra en el escalafón.");
        }
        if (tomas.findByResolucionId(r.getId()).isPresent()) {
            throw new ConflictoException("posesion-registrada", "La toma de posesión ya fue registrada.");
        }
        if (fechaAsuncion.isBefore(LocalDate.ofInstant(r.getFirmadaEn(), java.time.ZoneId.of("America/Lima")))) {
            throw new ReglaNegocioException("fecha-invalida", "La fecha de asunción no puede ser anterior a la resolución.");
        }
        firmas.exigir(actor, Nombramiento.Proposito.TOMA_POSESION, codigo);
        Plaza plaza = plazas.findById(a.getPlazaId()).orElseThrow();
        Map<String, Object> v = new HashMap<>();
        v.put("postulante", p.nombreCompleto());
        v.put("dni", p.getDni());
        v.put("resolucion", r.getNumero());
        v.put("institucion", plaza.getInstitucion().getNombre() + " (" + plaza.getInstitucion().getCodigoModular() + ")");
        v.put("cargo", plaza.getEspecialidad() + " · " + plaza.getNivel());
        v.put("plaza", plaza.getCodigoPlaza());
        v.put("fechaAsuncion", fechaAsuncion.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        v.put("escalafon", r.getEscalafonCodigo());
        v.put("fechaFirma", Soporte.FECHA_HORA.format(soporte.ahora()));
        var version = documentos.registrarGenerado(p.getExpedienteId(), Nombramiento.Generado.ACTA_TOMA_POSESION,
                "acta-toma-posesion-" + p.getCodigoExpediente() + ".pdf", pdf.generar("acta-toma-posesion", v), actor.id());
        TomaPosesion t = tomas.save(new TomaPosesion(r.getId(), fechaAsuncion, version.versionId(), version.sha256(), soporte.ahora()));
        motor.ejecutarTransicionSistema(p.getExpedienteId(), Nombramiento.Accion.TOMAR_POSESION,
                "Asume funciones el " + v.get("fechaAsuncion"), Map.of("sha256Resolucion", r.getSha256(),
                        "sha256ActaPosesion", version.sha256(), "fechaAsuncion", fechaAsuncion.toString()));
        return t;
    }

    public TomaPosesion tomaDe(UUID resolucionId) {
        return tomas.findByResolucionId(resolucionId).orElse(null);
    }

    private Map<String, Object> variables(String numero, Adjudicacion a, Postulacion p, Convocatoria c, boolean proyecto,
            Map<String, Object> firma) {
        Plaza plaza = plazas.findById(a.getPlazaId()).orElseThrow();
        Map<String, Object> v = new HashMap<>();
        v.put("numero", numero);
        v.put("proyecto", proyecto);
        v.put("convocatoria", c.getNombre());
        v.put("postulante", p.nombreCompleto());
        v.put("dni", p.getDni());
        v.put("plaza", plaza.getCodigoPlaza());
        v.put("institucion", plaza.getInstitucion().getNombre() + " (" + plaza.getInstitucion().getCodigoModular() + ")");
        v.put("distrito", plaza.getInstitucion().getDistrito());
        v.put("ugel", unidades.porId(plaza.getInstitucion().getUgelId()).map(DirectorioUnidades.UnidadResumen::nombre).orElse("-"));
        v.put("cargo", plaza.getEspecialidad() + " · " + plaza.getNivel());
        v.put("acta", a.getActaNumero());
        v.put("hashActa", a.getActaSha256());
        v.put("fecha", Soporte.FECHA.format(soporte.ahora()));
        v.put("firma", firma);
        return v;
    }

    private Adjudicacion adjudicacion(UUID id) {
        return adjudicaciones.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Adjudicación", id));
    }

    private Resolucion resolucion(UUID id) {
        return resoluciones.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Resolución", id));
    }
}
