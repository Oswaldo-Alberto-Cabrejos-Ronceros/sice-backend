package pe.gob.dreica.sice.indicadores.aplicacion;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.config.ConfigReloj;
import pe.gob.dreica.sice.compartido.hash.Hashes;
import pe.gob.dreica.sice.compartido.seguridad.ContextoSeguridad;
import pe.gob.dreica.sice.indicadores.dominio.LineaBaseExpediente;
import pe.gob.dreica.sice.indicadores.dominio.RepositorioLineaBase;

/**
 * Carga de la línea base AS-IS desde un CSV transcrito de las fichas físicas. Columnas fijas:
 * codigo_referencia,tipo_tramite,fecha_inicio,fecha_cierre,observaciones,dias_subsanacion,fuente
 * y luego una columna por hito con su código (E1, E2...). Fechas AAAA-MM-DD o AAAA-MM-DD HH:mm (hora de Lima).
 */
@Service
public class ServicioLineaBase {

    private static final int FIJAS = 7;
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final RepositorioLineaBase repositorio;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;

    public ServicioLineaBase(RepositorioLineaBase repositorio, ApplicationEventPublisher eventos, Clock reloj) {
        this.repositorio = repositorio;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    @Transactional
    public Resultado importar(byte[] csv) {
        String texto = new String(csv, StandardCharsets.UTF_8).replace("﻿", "");
        String[] lineas = texto.split("\\r?\\n");
        var errores = new ArrayList<String>();
        if (lineas.length < 2) {
            return new Resultado(0, List.of("El archivo no tiene filas de datos."));
        }
        String sep = lineas[0].contains(";") ? ";" : ",";
        String[] cabecera = Arrays.stream(lineas[0].split(sep)).map(String::trim).toArray(String[]::new);
        if (cabecera.length < FIJAS || !cabecera[0].equalsIgnoreCase("codigo_referencia")) {
            return new Resultado(0, List.of("Cabecera inválida: debe empezar con codigo_referencia,tipo_tramite,fecha_inicio,"
                    + "fecha_cierre,observaciones,dias_subsanacion,fuente y seguir con los hitos (E1,E2...)."));
        }
        String lote = Hashes.sha256(csv);
        var nuevos = new ArrayList<LineaBaseExpediente>();
        var codigos = new HashSet<String>();
        for (int i = 1; i < lineas.length; i++) {
            if (lineas[i].isBlank()) {
                continue;
            }
            String[] f = Arrays.stream(lineas[i].split(sep, -1)).map(String::trim).toArray(String[]::new);
            int n = i + 1;
            try {
                if (f.length < FIJAS) {
                    throw new IllegalArgumentException("faltan columnas");
                }
                if (f[0].isEmpty() || !codigos.add(f[0]) || repositorio.existsByCodigoReferencia(f[0])) {
                    throw new IllegalArgumentException("código vacío o repetido: " + f[0]);
                }
                Instant abierto = fecha(f[2]);
                if (abierto == null) {
                    throw new IllegalArgumentException("fecha_inicio obligatoria");
                }
                Map<String, Instant> hitos = new LinkedHashMap<>();
                for (int c = FIJAS; c < cabecera.length && c < f.length; c++) {
                    Instant marca = fecha(f[c]);
                    if (marca != null) {
                        hitos.put(cabecera[c].toUpperCase(), marca);
                    }
                }
                nuevos.add(new LineaBaseExpediente(f[0], f[1].toUpperCase(), abierto, fecha(f[3]),
                        f[4].isEmpty() ? 0 : Integer.parseInt(f[4]), f[5].isEmpty() ? null : new BigDecimal(f[5].replace(',', '.')),
                        f[6], hitos, lote, ContextoSeguridad.idActualONulo(), reloj.instant()));
            } catch (RuntimeException e) {
                errores.add("Línea " + n + ": " + (e instanceof DateTimeParseException ? "fecha inválida" : e.getMessage()));
            }
        }
        if (!errores.isEmpty()) {
            return new Resultado(0, errores);
        }
        repositorio.saveAll(nuevos);
        eventos.publishEvent(new LineaBaseImportada(lote, nuevos.size(), ContextoSeguridad.idActualONulo()));
        return new Resultado(nuevos.size(), List.of());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> resumen() {
        return repositorio.resumen().stream().map(r -> Map.<String, Object>of("tipoTramite", r[0], "expedientes", r[1],
                "desde", r[2], "hasta", r[3])).toList();
    }

    @Transactional
    public long eliminar(String tipoTramite) {
        long n = repositorio.deleteByTipoTramite(tipoTramite);
        eventos.publishEvent(new LineaBaseEliminada(tipoTramite, n, ContextoSeguridad.idActualONulo()));
        return n;
    }

    private static Instant fecha(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String v = valor.trim();
        LocalDateTime t = v.length() <= 10 ? LocalDate.parse(v).atTime(12, 0) : LocalDateTime.parse(v, FECHA_HORA);
        return t.atZone(ConfigReloj.ZONA_LIMA).toInstant();
    }

    public record Resultado(int importados, List<String> errores) {
    }

    record LineaBaseImportada(String lote, int expedientes, UUID actorId) implements pe.gob.dreica.sice.compartido.evento.EventoAuditable {
        public String accion() { return "LINEA_BASE_IMPORTADA"; }
        public String tipoRecurso() { return "LINEA_BASE"; }
        public String recursoId() { return lote; }
        public Map<String, Object> datos() { return Map.of("expedientes", expedientes, "sha256", lote); }
    }

    record LineaBaseEliminada(String tipoTramite, long expedientes, UUID actorId) implements pe.gob.dreica.sice.compartido.evento.EventoAuditable {
        public String accion() { return "LINEA_BASE_ELIMINADA"; }
        public String tipoRecurso() { return "LINEA_BASE"; }
        public String recursoId() { return tipoTramite; }
        public Map<String, Object> datos() { return Map.of("expedientes", expedientes); }
    }
}
