package pe.gob.dreica.sice.indicadores.aplicacion;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.auditoria.IntegridadBitacora;
import pe.gob.dreica.sice.compartido.config.ConfigReloj;
import pe.gob.dreica.sice.indicadores.ProveedorIndicadores;
import pe.gob.dreica.sice.indicadores.dominio.Estadisticas;
import pe.gob.dreica.sice.indicadores.dominio.LineaBaseExpediente;
import pe.gob.dreica.sice.indicadores.dominio.RepositorioLineaBase;
import pe.gob.dreica.sice.organizacion.CalendarioHabil;
import pe.gob.dreica.sice.transparencia.EstadisticasPublicas;

/**
 * P-16: indicadores de las tres variables de la tesis.
 * <ul>
 *   <li>Tiempo: ciclo total (primer a último hito, y registro a cierre) y por etapa, en días calendario y hábiles.</li>
 *   <li>Trazabilidad: % de etapas atendidas en plazo, % de expedientes observados, tiempo de subsanación y % de
 *       eventos con hash verificable.</li>
 *   <li>Transparencia: consultas ciudadanas, descargas y conjuntos de datos publicados.</li>
 * </ul>
 * Cada medida se calcula igual para la línea base (AS-IS) y para el sistema (TO-BE).
 */
@Service
@Transactional(readOnly = true)
public class ServicioIndicadores {

    private static final double SEGUNDOS_DIA = 86_400.0;

    private final DatosSistema sistema;
    private final RepositorioLineaBase lineaBase;
    private final CalendarioHabil calendario;
    private final IntegridadBitacora bitacora;
    private final EstadisticasPublicas publicas;
    private final List<ProveedorIndicadores> proveedores;
    private final Clock reloj;

    public ServicioIndicadores(DatosSistema sistema, RepositorioLineaBase lineaBase, CalendarioHabil calendario,
            IntegridadBitacora bitacora, EstadisticasPublicas publicas, ObjectProvider<ProveedorIndicadores> proveedores,
            Clock reloj) {
        this.sistema = sistema;
        this.lineaBase = lineaBase;
        this.calendario = calendario;
        this.bitacora = bitacora;
        this.publicas = publicas;
        this.proveedores = proveedores.orderedStream().toList();
        this.reloj = reloj;
    }

    public List<Map<String, Object>> tipos() {
        return sistema.tipos();
    }

    public Resumen resumen(String tipoTramite, LocalDate desde, LocalDate hasta) {
        Instant inicio = desde.atStartOfDay(ConfigReloj.ZONA_LIMA).toInstant();
        Instant fin = hasta.plusDays(1).atStartOfDay(ConfigReloj.ZONA_LIMA).toInstant();
        Instant ahora = reloj.instant();
        List<DatosSistema.Hito> hitos = sistema.hitos(tipoTramite);
        List<String> codigos = hitos.stream().map(DatosSistema.Hito::codigo).toList();

        var expSistema = sistema.expedientes(tipoTramite, inicio, fin).stream()
                .map(e -> new Muestra(e.abiertoEn(), e.cerradoEn(), e.hitos(), e.observaciones(),
                        e.diasSubsanacion() < 0 ? null : e.diasSubsanacion()))
                .toList();
        var expBase = lineaBase.findByTipoTramiteOrderByAbiertoEn(tipoTramite).stream()
                .map(l -> new Muestra(l.getAbiertoEn(), l.getCerradoEn(), l.getHitos(), l.getObservaciones(),
                        l.getDiasSubsanacion() == null ? null : l.getDiasSubsanacion().doubleValue()))
                .toList();

        Medicion medSistema = medir(expSistema, codigos);
        Medicion medBase = expBase.isEmpty() ? null : medir(expBase, codigos);

        var etapas = new ArrayList<Etapa>();
        for (int i = 1; i < hitos.size(); i++) {
            var a = hitos.get(i - 1);
            var b = hitos.get(i);
            List<Double> s = duraciones(expSistema, a.codigo(), b.codigo());
            List<Double> l = duraciones(expBase, a.codigo(), b.codigo());
            etapas.add(new Etapa(a.codigo() + "→" + b.codigo(), a.nombre() + " → " + b.nombre(), s.size(),
                    Estadisticas.media(s), Estadisticas.mediana(s), l.size(), Estadisticas.media(l), Estadisticas.mediana(l),
                    Estadisticas.variacion(Estadisticas.media(l), Estadisticas.media(s))));
        }

        long vencidos = sistema.expedientes(tipoTramite, inicio, fin).stream()
                .filter(e -> e.cerradoEn() == null && e.venceEn() != null && e.venceEn().isBefore(ahora)).count();
        long[] plazos = sistema.cumplimientoPlazos(tipoTramite, inicio, fin);
        var integridad = bitacora.resumen();
        var consultas = publicas.consultas(desde, hasta);

        var especificos = proveedores.stream().filter(p -> p.codigoTipoTramite().equals(tipoTramite))
                .flatMap(p -> p.indicadores(inicio, fin).stream()).toList();

        return new Resumen(tipoTramite, desde, hasta, ahora, medSistema, medBase, etapas, vencidos,
                Estadisticas.porcentaje(plazos[0], plazos[1]), plazos[1],
                new Trazabilidad(integridad.totalEventos(), integridad.eventosVerificados(),
                        Estadisticas.porcentaje(integridad.eventosVerificados(), integridad.totalEventos()), integridad.integra()),
                new Transparencia(consultas, consultas.values().stream().mapToLong(Long::longValue).sum(), publicas.conjuntosPublicados()),
                especificos);
    }

    /** Una fila por expediente (sistema y línea base) para la ficha de registro de tiempo y trazabilidad. */
    public Ficha ficha(String tipoTramite, LocalDate desde, LocalDate hasta) {
        Instant inicio = desde.atStartOfDay(ConfigReloj.ZONA_LIMA).toInstant();
        Instant fin = hasta.plusDays(1).atStartOfDay(ConfigReloj.ZONA_LIMA).toInstant();
        var hitos = sistema.hitos(tipoTramite).stream().map(DatosSistema.Hito::codigo).toList();
        var cabecera = new ArrayList<String>(List.of("origen", "codigo", "tipo_tramite", "estado", "fecha_inicio", "fecha_cierre"));
        hitos.forEach(h -> cabecera.add("hito_" + h));
        for (int i = 1; i < hitos.size(); i++) {
            cabecera.add("horas_" + hitos.get(i - 1) + "_" + hitos.get(i));
        }
        cabecera.addAll(List.of("ciclo_dias", "ciclo_dias_habiles", "observaciones", "dias_subsanacion", "plazo_vencido",
                "eventos_auditoria"));

        var filas = new ArrayList<List<Object>>();
        Instant ahora = reloj.instant();
        for (var e : sistema.expedientes(tipoTramite, inicio, fin)) {
            filas.add(fila("SISTEMA", e.codigo(), tipoTramite, e.estado(), e.abiertoEn(), e.cerradoEn(), e.hitos(), hitos,
                    e.observaciones(), e.diasSubsanacion() < 0 ? null : e.diasSubsanacion(),
                    e.cerradoEn() == null && e.venceEn() != null && e.venceEn().isBefore(ahora), e.eventosAuditoria()));
        }
        for (LineaBaseExpediente l : lineaBase.findByTipoTramiteOrderByAbiertoEn(tipoTramite)) {
            filas.add(fila("LINEA_BASE", l.getCodigoReferencia(), tipoTramite, l.getCerradoEn() == null ? "En trámite" : "Concluido",
                    l.getAbiertoEn(), l.getCerradoEn(), l.getHitos(), hitos, l.getObservaciones(),
                    l.getDiasSubsanacion() == null ? null : l.getDiasSubsanacion().doubleValue(), null, null));
        }
        var integridad = bitacora.resumen();
        return new Ficha(cabecera, filas, integridad.integra(), integridad.totalEventos(), ahora);
    }

    private List<Object> fila(String origen, String codigo, String tipo, String estado, Instant abierto, Instant cerrado,
            Map<String, Instant> marcas, List<String> hitos, int observaciones, Double diasSubsanacion, Boolean vencido,
            Long eventos) {
        var f = new ArrayList<Object>(List.of(origen, codigo, tipo, estado, abierto));
        f.add(cerrado);
        hitos.forEach(h -> f.add(marcas.get(h)));
        for (int i = 1; i < hitos.size(); i++) {
            Instant a = marcas.get(hitos.get(i - 1));
            Instant b = marcas.get(hitos.get(i));
            f.add(a == null || b == null ? null : redondear(Duration.between(a, b).toSeconds() / 3600.0));
        }
        Instant[] extremos = extremos(abierto, cerrado, marcas, hitos);
        f.add(extremos == null ? null : redondear(Duration.between(extremos[0], extremos[1]).toSeconds() / SEGUNDOS_DIA));
        f.add(extremos == null ? null : calendario.diasHabilesEntre(extremos[0], extremos[1]));
        f.add(observaciones);
        f.add(diasSubsanacion == null ? null : redondear(diasSubsanacion));
        f.add(vencido);
        f.add(eventos);
        return f;
    }

    // ---------------------------------------------------------------- cálculo

    record Muestra(Instant abiertoEn, Instant cerradoEn, Map<String, Instant> hitos, int observaciones, Double diasSubsanacion) {
    }

    private Medicion medir(List<Muestra> muestras, List<String> hitos) {
        var ciclosHitos = new ArrayList<Double>();
        var ciclosHabiles = new ArrayList<Double>();
        var ciclosExpediente = new ArrayList<Double>();
        var subsanaciones = new ArrayList<Double>();
        long cerrados = 0;
        long observados = 0;
        for (Muestra m : muestras) {
            if (m.cerradoEn() != null) {
                cerrados++;
                ciclosExpediente.add(dias(m.abiertoEn(), m.cerradoEn()));
            }
            if (!hitos.isEmpty() && m.hitos().containsKey(hitos.getFirst()) && m.hitos().containsKey(hitos.getLast())) {
                Instant a = m.hitos().get(hitos.getFirst());
                Instant b = m.hitos().get(hitos.getLast());
                ciclosHitos.add(dias(a, b));
                ciclosHabiles.add((double) calendario.diasHabilesEntre(a, b));
            }
            if (m.observaciones() > 0) {
                observados++;
            }
            if (m.diasSubsanacion() != null && m.diasSubsanacion() > 0) {
                subsanaciones.add(m.diasSubsanacion());
            }
        }
        return new Medicion(muestras.size(), cerrados,
                ciclosHitos.size(), Estadisticas.media(ciclosHitos), Estadisticas.mediana(ciclosHitos),
                Estadisticas.percentil(ciclosHitos, 90), Estadisticas.media(ciclosHabiles),
                Estadisticas.media(ciclosExpediente), Estadisticas.porcentaje(observados, muestras.size()),
                Estadisticas.media(subsanaciones));
    }

    private static List<Double> duraciones(List<Muestra> muestras, String desde, String hasta) {
        Function<Muestra, Double> d = m -> {
            Instant a = m.hitos().get(desde);
            Instant b = m.hitos().get(hasta);
            return a == null || b == null || b.isBefore(a) ? null : dias(a, b);
        };
        return muestras.stream().map(d).filter(java.util.Objects::nonNull).toList();
    }

    private static Instant[] extremos(Instant abierto, Instant cerrado, Map<String, Instant> marcas, List<String> hitos) {
        if (!hitos.isEmpty() && marcas.containsKey(hitos.getFirst()) && marcas.containsKey(hitos.getLast())) {
            return new Instant[] {marcas.get(hitos.getFirst()), marcas.get(hitos.getLast())};
        }
        return cerrado == null ? null : new Instant[] {abierto, cerrado};
    }

    private static double dias(Instant a, Instant b) {
        return Duration.between(a, b).toSeconds() / SEGUNDOS_DIA;
    }

    private static double redondear(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    // ---------------------------------------------------------------- vistas

    /** Tiempos en días. {@code cicloHitos*} usa del primer al último hito (E1→E6 en el nombramiento). */
    public record Medicion(long expedientes, long cerrados, long conCicloCompleto, Double cicloHitosMediaDias,
            Double cicloHitosMedianaDias, Double cicloHitosP90Dias, Double cicloHitosMediaDiasHabiles,
            Double cicloExpedienteMediaDias, Double pctObservados, Double subsanacionMediaDias) {
    }

    public record Etapa(String clave, String nombre, long nSistema, Double mediaDiasSistema, Double medianaDiasSistema,
            long nLineaBase, Double mediaDiasLineaBase, Double medianaDiasLineaBase, Double variacionPct) {
    }

    public record Trazabilidad(long eventosBitacora, long eventosVerificados, Double pctEventosVerificables, boolean cadenaIntegra) {
    }

    public record Transparencia(Map<String, Long> consultasPorRecurso, long consultasTotales, int conjuntosDatosPublicados) {
    }

    public record Resumen(String tipoTramite, LocalDate desde, LocalDate hasta, Instant calculadoEn, Medicion sistema,
            Medicion lineaBase, List<Etapa> etapas, long vencidosAbiertos, Double pctEtapasEnPlazo, long etapasConPlazo,
            Trazabilidad trazabilidad, Transparencia transparencia, List<ProveedorIndicadores.Indicador> especificos) {
    }

    public record Ficha(List<String> cabecera, List<List<Object>> filas, boolean cadenaIntegra, long eventosBitacora,
            Instant generadaEn) {
    }
}
