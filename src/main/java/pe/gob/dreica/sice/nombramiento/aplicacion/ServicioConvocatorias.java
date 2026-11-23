package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.datos.LectorTabla;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.hash.Hashes;
import pe.gob.dreica.sice.nombramiento.dominio.Convocatoria;
import pe.gob.dreica.sice.nombramiento.dominio.InstitucionEducativa;
import pe.gob.dreica.sice.nombramiento.dominio.Plaza;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioConvocatorias;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioInstituciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPlazas;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPostulaciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioTurnos;
import pe.gob.dreica.sice.nombramiento.dominio.TurnoAdjudicacion;
import pe.gob.dreica.sice.organizacion.DirectorioUnidades;

@Service
public class ServicioConvocatorias {

    private final RepositorioConvocatorias convocatorias;
    private final RepositorioInstituciones instituciones;
    private final RepositorioPlazas plazas;
    private final RepositorioPostulaciones postulaciones;
    private final RepositorioTurnos turnos;
    private final DirectorioUnidades unidades;
    private final Soporte soporte;

    public ServicioConvocatorias(RepositorioConvocatorias convocatorias, RepositorioInstituciones instituciones,
            RepositorioPlazas plazas, RepositorioPostulaciones postulaciones, RepositorioTurnos turnos,
            DirectorioUnidades unidades, Soporte soporte) {
        this.convocatorias = convocatorias;
        this.instituciones = instituciones;
        this.plazas = plazas;
        this.postulaciones = postulaciones;
        this.turnos = turnos;
        this.unidades = unidades;
        this.soporte = soporte;
    }

    @Transactional(readOnly = true)
    public List<Convocatoria> listar() {
        return convocatorias.findAllByOrderByCreadoEnDesc();
    }

    @Transactional
    public Convocatoria crear(String codigo, String nombre, int anio, Convocatoria.Parametros parametros) {
        if (convocatorias.existsByCodigo(codigo)) {
            throw new ConflictoException("convocatoria-duplicada", "Ya existe una convocatoria con el código " + codigo + ".");
        }
        validar(parametros);
        var c = convocatorias.save(new Convocatoria(codigo, nombre, anio, parametros, soporte.ahora()));
        soporte.auditar("CONVOCATORIA_CREADA", "CONVOCATORIA", codigo, null, Map.of("nombre", nombre));
        return c;
    }

    @Transactional
    public Convocatoria actualizarParametros(UUID id, Convocatoria.Parametros parametros) {
        validar(parametros);
        Convocatoria c = soporte.convocatoria(id);
        c.actualizarParametros(parametros);
        soporte.auditar("CONVOCATORIA_PARAMETROS", "CONVOCATORIA", c.getCodigo(), null, Map.of(
                "notaMinima", parametros.notaMinima(), "pesoExamen", parametros.pesoExamen(),
                "pesoExpediente", parametros.pesoExpediente(), "traslado", parametros.trasladoMin() + "-" + parametros.trasladoMax()));
        return c;
    }

    /** Fases que el Comité avanza manualmente; las demás avanzan al publicar resultados y cuadros. */
    @Transactional
    public Convocatoria avanzarFase(UUID id, Convocatoria.Fase fase) {
        Convocatoria c = soporte.convocatoria(id);
        switch (fase) {
            case EXAMEN -> {
                if (postulaciones.countByConvocatoriaId(id) == 0) {
                    throw new ReglaNegocioException("sin-inscritos", "No hay postulantes inscritos.");
                }
            }
            case CERRADA -> {
                boolean pendientes = turnos.findByConvocatoriaIdOrderByPuesto(id).stream()
                        .anyMatch(t -> t.getEstado() == TurnoAdjudicacion.Estado.PROGRAMADO
                                || t.getEstado() == TurnoAdjudicacion.Estado.EN_CURSO);
                if (pendientes) {
                    throw new ReglaNegocioException("turnos-pendientes", "Aún hay turnos de adjudicación pendientes.");
                }
            }
            default -> throw new ReglaNegocioException("fase-automatica",
                    "La fase " + fase + " se abre al publicar resultados o cuadros de méritos.");
        }
        c.avanzarA(fase);
        soporte.auditar("CONVOCATORIA_FASE", "CONVOCATORIA", c.getCodigo(), null, Map.of("fase", fase.name()));
        return c;
    }

    /** CSV: codigo_modular,nombre,ugel,distrito,latitud,longitud,rural. Crea o ignora las ya existentes. */
    @Transactional
    public ResultadoImportacion importarInstituciones(byte[] csv) {
        var errores = new ArrayList<String>();
        var nuevas = new ArrayList<InstitucionEducativa>();
        var filas = filas(csv);
        for (int i = 0; i < filas.size(); i++) {
            String[] f = filas.get(i);
            int linea = i + 2;
            if (f.length < 7) {
                errores.add("Línea " + linea + ": se esperaban 7 columnas.");
                continue;
            }
            var ugel = unidades.porCodigo(f[2]);
            if (ugel.isEmpty()) {
                errores.add("Línea " + linea + ": UGEL desconocida " + f[2] + ".");
                continue;
            }
            try {
                if (instituciones.findByCodigoModular(f[0]).isEmpty()) {
                    nuevas.add(new InstitucionEducativa(f[0], f[1], ugel.get().id(), f[3], Double.parseDouble(f[4]),
                            Double.parseDouble(f[5]), Boolean.parseBoolean(f[6])));
                }
            } catch (NumberFormatException e) {
                errores.add("Línea " + linea + ": coordenadas inválidas.");
            }
        }
        if (errores.isEmpty()) {
            instituciones.saveAll(nuevas);
            soporte.auditar("INSTITUCIONES_IMPORTADAS", "INSTITUCION", "lote", null,
                    Map.of("nuevas", nuevas.size(), "sha256", Hashes.sha256(csv)));
        }
        return new ResultadoImportacion(errores.isEmpty() ? nuevas.size() : 0, errores);
    }

    @Transactional(readOnly = true)
    public Resumen resumen(UUID id) {
        Map<String, Long> porEstado = new LinkedHashMap<>();
        for (Object[] fila : postulaciones.contarPorEstado(id)) {
            porEstado.put(String.valueOf(fila[0]), (Long) fila[1]);
        }
        Map<String, Long> plazasPorEstado = new LinkedHashMap<>();
        for (Plaza.Estado e : Plaza.Estado.values()) {
            plazasPorEstado.put(e.name(), plazas.countByConvocatoriaIdAndEstado(id, e));
        }
        return new Resumen(postulaciones.countByConvocatoriaId(id), porEstado, plazasPorEstado);
    }

    private void validar(Convocatoria.Parametros p) {
        if (p.pesoExamen().add(p.pesoExpediente()).compareTo(java.math.BigDecimal.ONE) != 0) {
            throw new ReglaNegocioException("pesos-invalidos", "Los pesos del examen y del expediente deben sumar 1.");
        }
        if (p.trasladoMin() < 0 || p.trasladoMax() < p.trasladoMin()) {
            throw new ReglaNegocioException("rango-traslado", "El rango de traslado es inválido.");
        }
        if (p.sedesExamen() == null || p.sedesExamen().isEmpty()) {
            throw new ReglaNegocioException("sin-sedes", "Indique al menos una sede de examen.");
        }
        if (p.turnosSimultaneos() < 1 || p.duracionTurnoMin() < 1 || p.tiempoConfirmacionSeg() < 30) {
            throw new ReglaNegocioException("parametros-turno", "Revise la duración de turnos y el tiempo de confirmación.");
        }
    }

    /** Filas de datos de un Excel (.xlsx) o CSV, sin la cabecera ni las filas vacías. */
    static List<String[]> filas(byte[] archivo) {
        return LectorTabla.leer(archivo).filas().stream().map(f -> f.celdas().toArray(String[]::new)).toList();
    }

    public record ResultadoImportacion(int importadas, List<String> errores) {
    }

    public record Resumen(long postulantes, Map<String, Long> postulacionesPorEstado, Map<String, Long> plazasPorEstado) {
    }
}
