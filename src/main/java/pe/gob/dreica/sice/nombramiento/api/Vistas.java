package pe.gob.dreica.sice.nombramiento.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import pe.gob.dreica.sice.nombramiento.aplicacion.ServicioConvocatorias;
import pe.gob.dreica.sice.nombramiento.dominio.Convocatoria;
import pe.gob.dreica.sice.nombramiento.dominio.Postulacion;
import pe.gob.dreica.sice.nombramiento.dominio.VinculoDeclarado;
import pe.gob.dreica.sice.organizacion.UnidadPlazo;

final class Vistas {

    private Vistas() {
    }

    record ConvocatoriaDto(UUID id, String codigo, String nombre, int anio, String fase, Instant fechaExamen,
            Instant reclamosHasta, Instant adjudicacionIniciadaEn) {
        static ConvocatoriaDto de(Convocatoria c) {
            return new ConvocatoriaDto(c.getId(), c.getCodigo(), c.getNombre(), c.getAnio(), c.getFase().name(),
                    c.getFechaExamen(), c.getReclamosHasta(), c.getAdjudicacionIniciadaEn());
        }
    }

    record ParametrosDto(BigDecimal notaMinima, BigDecimal pesoExamen, BigDecimal pesoExpediente,
            BigDecimal bonifDiscapacidad, BigDecimal bonifFfaa, List<String> sedesExamen, Instant fechaExamen,
            int plazoReclamosCantidad, UnidadPlazo plazoReclamosUnidad, int duracionTurnoMin, int tiempoConfirmacionSeg,
            int turnosSimultaneos, int trasladoMin, int trasladoMax, Instant inicioAdjudicacion) {
        static ParametrosDto de(Convocatoria c) {
            return new ParametrosDto(c.getNotaMinima(), c.getPesoExamen(), c.getPesoExpediente(), c.getBonifDiscapacidad(),
                    c.getBonifFfaa(), c.sedes(), c.getFechaExamen(), c.getPlazoReclamosCantidad(), c.getPlazoReclamosUnidad(),
                    c.getDuracionTurnoMin(), c.getTiempoConfirmacionSeg(), c.getTurnosSimultaneos(), c.getTrasladoMin(),
                    c.getTrasladoMax(), c.getInicioAdjudicacion());
        }
    }

    record ConvocatoriaDetalle(ConvocatoriaDto convocatoria, ParametrosDto parametros, ServicioConvocatorias.Resumen resumen) {
    }

    record Asistencia(UUID postulacionId, String codigo, String postulante, String dni, String sede, Instant fechaExamen,
            boolean asistio, String estado) {
        static Asistencia de(Postulacion p) {
            return new Asistencia(p.getId(), p.getCodigoExpediente(), p.nombreCompleto(), p.getDni(), p.getSedeExamen(),
                    p.getFechaExamen(), p.getAsistioExamenEn() != null, p.getEstadoExpediente());
        }
    }

    record VinculoDto(UUID id, String dni, String apellidos, String parentesco, Instant declaradoEn) {
        static VinculoDto de(VinculoDeclarado v) {
            return new VinculoDto(v.getId(), v.getDniPariente(), v.getApellidos(), v.getParentesco(), v.getDeclaradoEn());
        }
    }
}
