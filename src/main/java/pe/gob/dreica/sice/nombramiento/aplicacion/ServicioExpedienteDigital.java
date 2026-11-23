package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.compartido.hash.Hashes;
import pe.gob.dreica.sice.compartido.pdf.GeneradorPdf;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;
import pe.gob.dreica.sice.organizacion.DirectorioUnidades;

/** N-05: FUT digital prellenado y declaraciones juradas electrónicas, firmados con código. */
@Service
public class ServicioExpedienteDigital {

    private final GestorDocumentos documentos;
    private final GeneradorPdf pdf;
    private final ServicioFirmas firmas;
    private final DirectorioUnidades unidades;
    private final Soporte soporte;

    public ServicioExpedienteDigital(GestorDocumentos documentos, GeneradorPdf pdf, ServicioFirmas firmas,
            DirectorioUnidades unidades, Soporte soporte) {
        this.documentos = documentos;
        this.pdf = pdf;
        this.firmas = firmas;
        this.unidades = unidades;
        this.soporte = soporte;
    }

    @Transactional
    public Map<String, String> firmarFutYDeclaraciones(UUID postulacionId, String codigo, UsuarioActual actor) {
        Postulacion p = soporte.postulacionPropia(postulacionId, actor);
        String estado = p.getEstadoExpediente();
        if (!Nombramiento.Estado.EXPEDIENTE_HABILITADO.equals(estado) && !Nombramiento.Estado.OBSERVADO.equals(estado)) {
            throw new ConflictoException("etapa-incorrecta", "Solo puede firmar el FUT mientras prepara o subsana su expediente.");
        }
        firmas.exigir(actor, Nombramiento.Proposito.FUT_DJ, codigo);
        String fecha = Soporte.FECHA_HORA.format(soporte.ahora());
        String verificacion = Hashes.sha256(p.getId() + "|" + fecha + "|" + p.getDni()).substring(0, 16).toUpperCase();

        Map<String, Object> v = new HashMap<>();
        v.put("postulante", p.nombreCompleto());
        v.put("dni", p.getDni());
        v.put("domicilio", p.getDomicilio());
        v.put("celular", p.getCelular());
        v.put("correo", p.getCorreo());
        v.put("expediente", p.getCodigoExpediente());
        v.put("especialidad", p.getEspecialidad());
        v.put("nivel", p.getNivel());
        v.put("ugel", unidades.porId(p.getUgelId()).map(DirectorioUnidades.UnidadResumen::nombre).orElse("-"));
        v.put("institucionFormacion", p.getInstitucionFormacion());
        v.put("anioEgreso", p.getAnioEgreso());
        v.put("fechaFirma", fecha);
        v.put("codigoVerificacion", verificacion);

        var fut = documentos.registrarVersion(p.getExpedienteId(), Nombramiento.Requisito.FUT, "FUT-firmado.pdf",
                pdf.generar("fut", v), actor.id());
        var dj = documentos.registrarVersion(p.getExpedienteId(), Nombramiento.Requisito.DECLARACIONES_JURADAS,
                "declaraciones-juradas-firmadas.pdf", pdf.generar("declaraciones-juradas", v), actor.id());
        soporte.auditar("FIRMA_FUT_DJ", "POSTULACION", p.getCodigoExpediente(), p.getExpedienteId(),
                Map.of("fut", fut.sha256(), "declaraciones", dj.sha256(), "codigoVerificacion", verificacion));
        return Map.of("fut", fut.sha256(), "declaracionesJuradas", dj.sha256());
    }
}
