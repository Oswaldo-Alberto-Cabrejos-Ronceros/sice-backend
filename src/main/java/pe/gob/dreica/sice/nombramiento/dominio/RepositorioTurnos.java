package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioTurnos extends JpaRepository<TurnoAdjudicacion, UUID> {
    List<TurnoAdjudicacion> findByConvocatoriaIdOrderByPuesto(UUID convocatoriaId);

    List<TurnoAdjudicacion> findByConvocatoriaIdAndEstadoOrderByPuesto(UUID convocatoriaId, TurnoAdjudicacion.Estado estado);

    Optional<TurnoAdjudicacion> findByPostulacionId(UUID postulacionId);
}
