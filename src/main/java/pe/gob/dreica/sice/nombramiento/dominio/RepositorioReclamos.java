package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioReclamos extends JpaRepository<Reclamo, UUID> {
    List<Reclamo> findByCuadroIdOrderByPresentadoEn(UUID cuadroId);

    boolean existsByPostulacionIdAndCuadroId(UUID postulacionId, UUID cuadroId);

    long countByCuadroIdAndEstado(UUID cuadroId, Reclamo.Estado estado);

    List<Reclamo> findByPostulacionIdOrderByPresentadoEnDesc(UUID postulacionId);
}
