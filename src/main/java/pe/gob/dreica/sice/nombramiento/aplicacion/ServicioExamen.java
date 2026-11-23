package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.error.RecursoNoEncontradoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.hash.Hashes;
import pe.gob.dreica.sice.nombramiento.dominio.Convocatoria;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPostulaciones;
import pe.gob.dreica.sice.tramite.MotorTramites;

/** N-04: identidad en el examen (QR), carga de resultados y publicación (E2). */
@Service
public class ServicioExamen {

    private final RepositorioPostulaciones postulaciones;
    private final MotorTramites motor;
    private final Soporte soporte;

    public ServicioExamen(RepositorioPostulaciones postulaciones, MotorTramites motor, Soporte soporte) {
        this.postulaciones = postulaciones;
        this.motor = motor;
        this.soporte = soporte;
    }

    @Transactional(readOnly = true)
    public Postulacion porCodigo(String codigoExpediente) {
        return postulaciones.findByCodigoExpediente(codigoExpediente.trim().toUpperCase())
                .orElseThrow(() -> new RecursoNoEncontradoException("Postulación", codigoExpediente));
    }

    @Transactional
    public Postulacion registrarAsistencia(String codigoExpediente) {
        Postulacion p = porCodigo(codigoExpediente);
        soporte.convocatoria(p.getConvocatoriaId()).exigirFase(Convocatoria.Fase.EXAMEN);
        p.registrarAsistencia(soporte.ahora());
        soporte.auditar("ASISTENCIA_EXAMEN", "POSTULACION", p.getCodigoExpediente(), p.getExpedienteId(),
                Map.of("sede", String.valueOf(p.getSedeExamen())));
        return p;
    }

    /** CSV dni,puntaje. Con {@code confirmar=false} solo valida y muestra la vista previa. */
    @Transactional
    public CargaResultados cargarResultados(UUID convocatoriaId, byte[] csv, boolean confirmar) {
        Convocatoria c = soporte.convocatoria(convocatoriaId);
        c.exigirFase(Convocatoria.Fase.EXAMEN);
        var filas = new ArrayList<FilaResultado>();
        var vistos = new HashSet<String>();
        int errores = 0;
        for (String[] f : ServicioConvocatorias.filas(csv)) {
            String dni = f[0];
            String error = null;
            BigDecimal puntaje = null;
            Postulacion p = postulaciones.findByConvocatoriaIdAndDni(convocatoriaId, dni).orElse(null);
            if (p == null) {
                error = "DNI no inscrito en la convocatoria";
            } else if (!vistos.add(dni)) {
                error = "DNI repetido en el archivo";
            } else {
                try {
                    puntaje = new BigDecimal(f.length > 1 ? f[1].replace(',', '.') : "");
                    if (puntaje.signum() < 0 || puntaje.compareTo(BigDecimal.valueOf(100)) > 0) {
                        error = "El puntaje debe estar entre 0 y 100";
                    }
                } catch (NumberFormatException e) {
                    error = "Puntaje no numérico";
                }
            }
            if (error != null) {
                errores++;
            }
            boolean aprueba = error == null && puntaje.compareTo(c.getNotaMinima()) >= 0;
            filas.add(new FilaResultado(dni, p == null ? null : p.nombreCompleto(), puntaje, aprueba, error));
        }
        if (confirmar && errores == 0) {
            for (FilaResultado f : filas) {
                postulaciones.findByConvocatoriaIdAndDni(convocatoriaId, f.dni()).orElseThrow().registrarPuntajeExamen(f.puntaje());
            }
            soporte.auditar("RESULTADOS_EXAMEN_CARGADOS", "CONVOCATORIA", c.getCodigo(), null,
                    Map.of("filas", filas.size(), "sha256", Hashes.sha256(csv)));
        }
        return new CargaResultados(filas, errores, confirmar && errores == 0);
    }

    /** E2 para cada inscrito: aprobado → expediente digital habilitado; desaprobado o ausente → concluye. */
    @Transactional
    public Map<String, Long> publicarResultados(UUID convocatoriaId) {
        Convocatoria c = soporte.convocatoria(convocatoriaId);
        c.exigirFase(Convocatoria.Fase.EXAMEN);
        List<Postulacion> inscritos = postulaciones.findByConvocatoriaIdAndEstadoExpedienteIn(convocatoriaId,
                List.of(Nombramiento.Estado.INSCRITO));
        if (inscritos.stream().noneMatch(p -> p.getPuntajeExamen() != null)) {
            throw new ReglaNegocioException("sin-resultados", "Cargue los resultados del examen antes de publicarlos.");
        }
        long aprobados = 0;
        for (Postulacion p : inscritos) {
            Map<String, Object> datos = new HashMap<>();
            datos.put("puntajeExamen", p.getPuntajeExamen() == null ? "AUSENTE" : p.getPuntajeExamen());
            datos.put("notaMinima", c.getNotaMinima());
            if (p.getPuntajeExamen() != null && p.getPuntajeExamen().compareTo(c.getNotaMinima()) >= 0) {
                motor.ejecutarTransicion(p.getExpedienteId(), Nombramiento.Accion.PUBLICAR_APROBADO, "", datos);
                aprobados++;
            } else {
                String motivo = p.getPuntajeExamen() == null ? "No rindió el examen." : "No alcanzó la nota mínima.";
                motor.ejecutarTransicion(p.getExpedienteId(), Nombramiento.Accion.PUBLICAR_DESAPROBADO, motivo, datos);
            }
        }
        c.avanzarA(Convocatoria.Fase.EVALUACION);
        soporte.auditar("RESULTADOS_EXAMEN_PUBLICADOS", "CONVOCATORIA", c.getCodigo(), null,
                Map.of("inscritos", inscritos.size(), "aprobados", aprobados));
        return Map.of("inscritos", (long) inscritos.size(), "aprobados", aprobados);
    }

    public record FilaResultado(String dni, String nombre, BigDecimal puntaje, boolean aprueba, String error) {
    }

    public record CargaResultados(List<FilaResultado> filas, int errores, boolean guardado) {
    }
}
