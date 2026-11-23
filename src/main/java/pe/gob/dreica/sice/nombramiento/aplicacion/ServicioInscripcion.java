package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.config.ConfigReloj;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.pdf.GeneradorPdf;
import pe.gob.dreica.sice.compartido.qr.GeneradorQr;
import pe.gob.dreica.sice.compartido.seguridad.UsuarioActual;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.identidad.RegistroConsentimientos;
import pe.gob.dreica.sice.integracion.ServicioExternoNoDisponibleException;
import pe.gob.dreica.sice.integracion.ServicioReniec;
import pe.gob.dreica.sice.nombramiento.dominio.Convocatoria;
import pe.gob.dreica.sice.nombramiento.dominio.Plaza;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPlazas;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPostulaciones;
import pe.gob.dreica.sice.organizacion.DirectorioUnidades;
import pe.gob.dreica.sice.tramite.MotorTramites;

/** N-02 y N-03: inscripción con datos de RENIEC ("una sola vez"), declaración jurada firmada y constancia con QR. */
@Service
public class ServicioInscripcion {

    private final RepositorioPostulaciones postulaciones;
    private final RepositorioPlazas plazas;
    private final ServicioReniec reniec;
    private final RegistroConsentimientos consentimientos;
    private final ServicioFirmas firmas;
    private final MotorTramites motor;
    private final GestorDocumentos documentos;
    private final GeneradorPdf pdf;
    private final DirectorioUnidades unidades;
    private final Soporte soporte;
    private final String urlConsulta;

    public ServicioInscripcion(RepositorioPostulaciones postulaciones, RepositorioPlazas plazas, ServicioReniec reniec,
            RegistroConsentimientos consentimientos, ServicioFirmas firmas, MotorTramites motor,
            GestorDocumentos documentos, GeneradorPdf pdf, DirectorioUnidades unidades, Soporte soporte,
            @org.springframework.beans.factory.annotation.Value("${sice.portal.url-consulta}") String urlConsulta) {
        this.postulaciones = postulaciones;
        this.plazas = plazas;
        this.reniec = reniec;
        this.consentimientos = consentimientos;
        this.firmas = firmas;
        this.motor = motor;
        this.documentos = documentos;
        this.pdf = pdf;
        this.unidades = unidades;
        this.soporte = soporte;
        this.urlConsulta = urlConsulta;
    }

    public ServicioReniec.PersonaReniec prellenado(UsuarioActual actor) {
        try {
            return reniec.consultar(actor.dni()).orElseThrow(() -> new ReglaNegocioException("dni-no-encontrado",
                    "RENIEC no devolvió datos para su DNI. Acérquese a la Mesa de Partes."));
        } catch (ServicioExternoNoDisponibleException e) {
            throw new ReglaNegocioException("reniec-no-disponible",
                    "RENIEC no responde en este momento. Intente nuevamente en unos minutos.");
        }
    }

    /** Combinaciones UGEL / nivel / especialidad / modalidad con plazas convocadas (para restringir el formulario). */
    @Transactional(readOnly = true)
    public List<Opcion> opciones(UUID convocatoriaId) {
        Set<Opcion> resultado = new LinkedHashSet<>();
        for (Plaza p : plazas.findByConvocatoriaIdOrderByCodigoPlaza(convocatoriaId)) {
            UUID ugel = p.getInstitucion().getUgelId();
            String nombreUgel = unidades.porId(ugel).map(DirectorioUnidades.UnidadResumen::nombre).orElse("-");
            resultado.add(new Opcion(ugel, nombreUgel, p.getNivel(), p.getEspecialidad(), p.getModalidad()));
        }
        return resultado.stream()
                .sorted(Comparator.comparing(Opcion::ugel).thenComparing(Opcion::nivel).thenComparing(Opcion::especialidad))
                .toList();
    }

    @Transactional
    public Postulacion inscribir(UUID convocatoriaId, Datos d, UsuarioActual actor) {
        Convocatoria c = soporte.convocatoria(convocatoriaId);
        c.exigirFase(Convocatoria.Fase.INSCRIPCION);
        if (!consentimientos.tieneVigente(actor.id(), RegistroConsentimientos.FINALIDAD_TRAMITES)) {
            throw new ReglaNegocioException("sin-consentimiento",
                    "Debe aceptar el tratamiento de sus datos personales (Mi perfil) antes de inscribirse.");
        }
        if (postulaciones.findByConvocatoriaIdAndUsuarioId(convocatoriaId, actor.id()).isPresent()) {
            throw new ConflictoException("inscripcion-duplicada", "Ya está inscrito en esta convocatoria.");
        }
        validarReglas(convocatoriaId, d);
        firmas.exigir(actor, Nombramiento.Proposito.DJ_INSCRIPCION, d.codigoFirma());
        var persona = prellenado(actor);

        var datosPersonales = new Postulacion.DatosPersonales(persona.dni(), persona.nombres(), persona.apellidos(),
                persona.fechaNacimiento(), persona.domicilio().texto(), persona.domicilio().ubicacion());
        var datos = new Postulacion.DatosPostulacion(d.celular(), d.correo(), d.institucionFormacion(), d.anioEgreso(),
                d.especialidad(), d.nivel(), d.modalidad(), d.ugelId(), d.tiposPlaza(), d.discapacidad(), d.licenciadoFfaa());
        var p = new Postulacion(convocatoriaId, actor.id(), datosPersonales, datos, soporte.ahora());
        List<String> sedes = c.sedes();
        p.asignarExamen(sedes.get((int) (postulaciones.countByConvocatoriaId(convocatoriaId) % sedes.size())), c.getFechaExamen());

        var expediente = motor.crear(Nombramiento.TIPO, "Nombramiento docente " + c.getAnio() + " · " + d.especialidad(),
                actor.id(), Map.of("convocatoria", c.getCodigo()));
        p.vincularExpediente(expediente.id(), expediente.codigo(), expediente.estado());
        postulaciones.saveAndFlush(p);

        Map<String, Object> auditoria = new HashMap<>();
        auditoria.put("convocatoria", c.getCodigo());
        auditoria.put("sedeExamen", p.getSedeExamen());
        auditoria.put("declaracionJuradaFirmada", true);
        motor.ejecutarTransicion(expediente.id(), Nombramiento.Accion.INSCRIBIR, "", auditoria);
        generarConstancia(c, p);
        return p;
    }

    private void validarReglas(UUID convocatoriaId, Datos d) {
        var errores = new ArrayList<String>();
        int anioActual = Year.now(ConfigReloj.ZONA_LIMA).getValue();
        if (d.anioEgreso() < 1960 || d.anioEgreso() > anioActual) {
            errores.add("El año de egreso debe estar entre 1960 y " + anioActual + ".");
        }
        if (d.tiposPlaza().contains("RELIGIOSA") && !d.especialidad().toUpperCase().contains("RELIGIOSA")) {
            errores.add("Las plazas de Educación Religiosa son solo para esa especialidad.");
        }
        boolean hayPlazas = opciones(convocatoriaId).stream().anyMatch(o -> o.ugelId().equals(d.ugelId())
                && o.nivel().equalsIgnoreCase(d.nivel()) && o.especialidad().equalsIgnoreCase(d.especialidad())
                && o.modalidad().equalsIgnoreCase(d.modalidad()));
        if (!hayPlazas) {
            errores.add("No hay plazas convocadas para la UGEL, nivel y especialidad elegidos.");
        }
        if (!errores.isEmpty()) {
            throw new ReglaNegocioException("inscripcion-invalida", String.join(" ", errores));
        }
    }

    private void generarConstancia(Convocatoria c, Postulacion p) {
        String enlace = urlConsulta + "?codigo=" + p.getCodigoExpediente();
        Map<String, Object> v = new HashMap<>();
        v.put("convocatoria", c.getNombre());
        v.put("expediente", p.getCodigoExpediente());
        v.put("postulante", p.nombreCompleto());
        v.put("dni", p.getDni());
        v.put("especialidad", p.getEspecialidad());
        v.put("nivel", p.getNivel());
        v.put("ugel", unidades.porId(p.getUgelId()).map(DirectorioUnidades.UnidadResumen::nombre).orElse("-"));
        v.put("tipos", p.tipos().isEmpty() ? "Regular" : String.join(", ", p.tipos()));
        v.put("sede", p.getSedeExamen());
        v.put("fechaExamen", p.getFechaExamen() == null ? "Por publicar" : Soporte.FECHA_HORA.format(p.getFechaExamen()));
        v.put("inscritoEn", Soporte.FECHA_HORA.format(p.getInscritoEn()));
        v.put("qr", GeneradorQr.dataUri(enlace, 220));
        v.put("enlace", enlace);
        byte[] contenido = pdf.generar("constancia-inscripcion", v);
        documentos.registrarGenerado(p.getExpedienteId(), Nombramiento.Generado.CONSTANCIA,
                "constancia-" + p.getCodigoExpediente() + ".pdf", contenido, p.getUsuarioId());
    }

    public record Datos(String celular, String correo, String institucionFormacion, int anioEgreso, String especialidad,
            String nivel, String modalidad, UUID ugelId, Set<String> tiposPlaza, boolean discapacidad,
            boolean licenciadoFfaa, String codigoFirma) {
    }

    public record Opcion(UUID ugelId, String ugel, String nivel, String especialidad, String modalidad) {
    }
}
