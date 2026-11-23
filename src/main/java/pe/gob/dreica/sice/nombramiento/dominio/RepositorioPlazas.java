package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

public interface RepositorioPlazas extends JpaRepository<Plaza, UUID> {
    List<Plaza> findByConvocatoriaIdOrderByCodigoPlaza(UUID convocatoriaId);

    List<Plaza> findByConvocatoriaIdAndEstado(UUID convocatoriaId, Plaza.Estado estado);

    boolean existsByConvocatoriaIdAndCodigoPlaza(UUID convocatoriaId, String codigoPlaza);

    long countByConvocatoriaIdAndEstado(UUID convocatoriaId, Plaza.Estado estado);

    /**
     * Bloqueo pesimista sin espera (FOR UPDATE NOWAIT): si otra transacción está reservando la misma plaza,
     * falla de inmediato en lugar de esperar, y el docente puede elegir otra.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "0"))
    @Query("select p from Plaza p where p.id = :id")
    Optional<Plaza> bloquear(UUID id);
}
