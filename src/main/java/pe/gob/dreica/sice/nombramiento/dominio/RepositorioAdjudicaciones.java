package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioAdjudicaciones extends JpaRepository<Adjudicacion, UUID> {
    Optional<Adjudicacion> findByPostulacionIdAndVigenteTrue(UUID postulacionId);

    List<Adjudicacion> findByConvocatoriaIdAndVigenteTrueOrderByAdjudicadaEn(UUID convocatoriaId);

    long countByPlazaIdAndVigenteTrue(UUID plazaId);
}
