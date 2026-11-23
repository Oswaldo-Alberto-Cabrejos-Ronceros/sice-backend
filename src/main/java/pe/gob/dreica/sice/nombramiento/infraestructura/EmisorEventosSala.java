package pe.gob.dreica.sice.nombramiento.infraestructura;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import pe.gob.dreica.sice.nombramiento.EventosNombramiento.CambioAdjudicacion;

/**
 * Server-Sent Events de la sala de adjudicación. Solo envía señales ("actualizar"), nunca datos personales: los
 * clientes vuelven a pedir la información por la API autenticada. Se emite después del commit.
 */
@Component
public class EmisorEventosSala {

    private final Map<UUID, List<SseEmitter>> suscriptores = new ConcurrentHashMap<>();

    public SseEmitter suscribir(UUID convocatoriaId) {
        SseEmitter emisor = new SseEmitter(0L);
        var lista = suscriptores.computeIfAbsent(convocatoriaId, k -> new CopyOnWriteArrayList<>());
        lista.add(emisor);
        emisor.onCompletion(() -> lista.remove(emisor));
        emisor.onTimeout(() -> lista.remove(emisor));
        emisor.onError(e -> lista.remove(emisor));
        enviar(emisor, "conectado");
        return emisor;
    }

    @TransactionalEventListener(fallbackExecution = true)
    void alCambiar(CambioAdjudicacion evento) {
        suscriptores.getOrDefault(evento.convocatoriaId(), List.of()).forEach(e -> enviar(e, evento.tipo()));
    }

    /** Mantiene vivas las conexiones a través de proxies que cortan conexiones inactivas. */
    @Scheduled(fixedDelay = 25_000)
    void latido() {
        suscriptores.values().forEach(lista -> lista.forEach(e -> enviar(e, "latido")));
    }

    private void enviar(SseEmitter emisor, String tipo) {
        try {
            emisor.send(SseEmitter.event().name("actualizar").data(tipo));
        } catch (IOException | IllegalStateException e) {
            emisor.completeWithError(e);
        }
    }
}
