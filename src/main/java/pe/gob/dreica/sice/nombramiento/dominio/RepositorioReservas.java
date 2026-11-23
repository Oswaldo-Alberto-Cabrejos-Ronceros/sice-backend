package pe.gob.dreica.sice.nombramiento.dominio;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RepositorioReservas extends JpaRepository<ReservaPlaza, UUID> {
    Optional<ReservaPlaza> findFirstByPostulacionIdAndEstado(UUID postulacionId, ReservaPlaza.Estado estado);

    List<ReservaPlaza> findByEstadoAndExpiraEnBefore(ReservaPlaza.Estado estado, Instant limite);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ReservaPlaza r where r.id = :id")
    Optional<ReservaPlaza> bloquear(UUID id);
}
