package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RepositorioResoluciones extends JpaRepository<Resolucion, UUID> {
    Optional<Resolucion> findByAdjudicacionId(UUID adjudicacionId);

    List<Resolucion> findByEstadoOrderByFirmadaEnDesc(Resolucion.Estado estado);

    @Query(value = "select nextval('seq_resolucion')", nativeQuery = true)
    long siguienteNumero();

    @Query(value = "select nextval('seq_acta_adjudicacion')", nativeQuery = true)
    long siguienteNumeroActa();
}
