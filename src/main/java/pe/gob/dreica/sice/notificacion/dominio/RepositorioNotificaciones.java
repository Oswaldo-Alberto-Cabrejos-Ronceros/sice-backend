package pe.gob.dreica.sice.notificacion.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import pe.gob.dreica.sice.notificacion.Canal;

public interface RepositorioNotificaciones extends JpaRepository<Notificacion, UUID> {

    Page<Notificacion> findByDestinatarioIdAndCanalOrderByCreadaEnDesc(UUID destinatarioId, Canal canal, Pageable pagina);

    Page<Notificacion> findByDestinatarioIdAndCanalAndLeidaEnIsNullOrderByCreadaEnDesc(UUID destinatarioId, Canal canal, Pageable pagina);

    long countByDestinatarioIdAndCanalAndLeidaEnIsNull(UUID destinatarioId, Canal canal);

    Optional<Notificacion> findByIdAndDestinatarioId(UUID id, UUID destinatarioId);

    List<Notificacion> findByEstadoAndIntentosLessThan(Notificacion.Estado estado, int intentos);

    @Query("select n from Notificacion n where n.destinatarioId = :destinatarioId and n.canal = :canal and n.leidaEn is null")
    List<Notificacion> noLeidas(UUID destinatarioId, Canal canal);

    List<Notificacion> findByExpedienteIdOrderByCreadaEn(UUID expedienteId);
}
