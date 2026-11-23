package pe.gob.dreica.sice.tramite.dominio;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface RepositorioExpedientes extends JpaRepository<Expediente, UUID>, JpaSpecificationExecutor<Expediente> {

    @EntityGraph(attributePaths = {"estado", "tipoTramite"})
    Optional<Expediente> findByCodigo(String codigo);

    @Override
    @EntityGraph(attributePaths = {"estado", "tipoTramite"})
    Page<Expediente> findAll(Specification<Expediente> especificacion, Pageable pagina);

    @EntityGraph(attributePaths = {"estado", "tipoTramite"})
    java.util.List<Expediente> findByCerradoEnIsNullAndVenceEnBefore(java.time.Instant limite);

    @Query(value = "select nextval('seq_expediente')", nativeQuery = true)
    long siguienteNumero();

    @Query(value = "select nextval('seq_cargo')", nativeQuery = true)
    long siguienteNumeroCargo();
}
