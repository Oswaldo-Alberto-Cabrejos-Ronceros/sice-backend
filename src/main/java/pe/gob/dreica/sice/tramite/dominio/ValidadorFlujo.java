package pe.gob.dreica.sice.tramite.dominio;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reglas de consistencia de un flujo antes de guardarlo. Devuelve todos los errores, no solo el primero. */
public final class ValidadorFlujo {

    private ValidadorFlujo() {
    }

    public static List<String> validar(DefinicionFlujo d) {
        List<String> errores = new ArrayList<>();
        if (d.estados() == null || d.estados().isEmpty()) {
            errores.add("El flujo debe tener al menos un estado.");
            return errores;
        }
        Set<String> estados = new HashSet<>();
        for (var e : d.estados()) {
            if (!estados.add(e.codigo())) {
                errores.add("Estado duplicado: " + e.codigo());
            }
            if ((e.plazoCantidad() == null) != (e.plazoUnidad() == null)) {
                errores.add("El plazo del estado " + e.codigo() + " debe indicar cantidad y unidad.");
            }
            if (e.inicial() && e.esFinal()) {
                errores.add("El estado " + e.codigo() + " no puede ser inicial y final a la vez.");
            }
        }
        long iniciales = d.estados().stream().filter(DefinicionFlujo.EstadoDef::inicial).count();
        if (iniciales != 1) {
            errores.add("Debe haber exactamente un estado inicial (hay " + iniciales + ").");
        }
        Set<String> finales = new HashSet<>();
        d.estados().stream().filter(DefinicionFlujo.EstadoDef::esFinal).forEach(e -> finales.add(e.codigo()));
        if (finales.isEmpty()) {
            errores.add("Debe haber al menos un estado final.");
        }

        Set<String> hitos = new HashSet<>();
        if (d.hitos() != null) {
            d.hitos().forEach(h -> {
                if (!hitos.add(h.codigo())) {
                    errores.add("Hito duplicado: " + h.codigo());
                }
            });
        }

        Map<String, Set<String>> grafo = new HashMap<>();
        Set<String> accionesPorOrigen = new HashSet<>();
        for (var t : d.transiciones() == null ? List.<DefinicionFlujo.TransicionDef>of() : d.transiciones()) {
            if (!estados.contains(t.origen())) {
                errores.add("La transición " + t.accion() + " parte de un estado inexistente: " + t.origen());
            }
            if (!estados.contains(t.destino())) {
                errores.add("La transición " + t.accion() + " llega a un estado inexistente: " + t.destino());
            }
            if (finales.contains(t.origen())) {
                errores.add("La transición " + t.accion() + " no puede salir del estado final " + t.origen() + ".");
            }
            if (!accionesPorOrigen.add(t.origen() + "/" + t.accion())) {
                errores.add("Acción repetida desde el estado " + t.origen() + ": " + t.accion());
            }
            if (t.hito() != null && !hitos.contains(t.hito())) {
                errores.add("La transición " + t.accion() + " marca un hito inexistente: " + t.hito());
            }
            if (t.permiso() == null || t.permiso().isBlank()) {
                errores.add("La transición " + t.accion() + " debe indicar el permiso requerido.");
            }
            grafo.computeIfAbsent(t.origen(), k -> new HashSet<>()).add(t.destino());
        }

        Set<String> requisitos = new HashSet<>();
        for (var r : d.requisitos() == null ? List.<DefinicionFlujo.RequisitoDef>of() : d.requisitos()) {
            if (!requisitos.add(r.codigo())) {
                errores.add("Requisito duplicado: " + r.codigo());
            }
            try {
                EvaluadorCondiciones.validar(r.condicion());
            } catch (EvaluadorCondiciones.CondicionInvalidaException ex) {
                errores.add("Condición inválida en el requisito " + r.codigo() + ": " + ex.getMessage());
            }
        }

        if (iniciales == 1 && errores.isEmpty()) {
            String inicial = d.estados().stream().filter(DefinicionFlujo.EstadoDef::inicial).findFirst().orElseThrow().codigo();
            Set<String> alcanzables = alcanzables(inicial, grafo);
            for (String e : estados) {
                if (!alcanzables.contains(e)) {
                    errores.add("El estado " + e + " no es alcanzable desde el estado inicial.");
                } else if (!finales.contains(e) && alcanzables(e, grafo).stream().noneMatch(finales::contains)) {
                    errores.add("Desde el estado " + e + " no se puede llegar a ningún estado final.");
                }
            }
        }
        return errores;
    }

    private static Set<String> alcanzables(String desde, Map<String, Set<String>> grafo) {
        Set<String> visitados = new HashSet<>();
        var pendientes = new ArrayDeque<String>();
        pendientes.add(desde);
        while (!pendientes.isEmpty()) {
            String actual = pendientes.poll();
            if (visitados.add(actual)) {
                pendientes.addAll(grafo.getOrDefault(actual, Set.of()));
            }
        }
        return visitados;
    }
}
