package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RepositorioConvocatorias extends JpaRepository<Convocatoria, UUID> {
    List<Convocatoria> findAllByOrderByCreadoEnDesc();

    List<Convocatoria> findByFase(Convocatoria.Fase fase);

    boolean existsByCodigo(String codigo);

    /** Serializa la conducción de la adjudicación (tarea programada y acciones de usuarios). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Convocatoria c where c.id = :id")
    Optional<Convocatoria> bloquear(UUID id);
}
