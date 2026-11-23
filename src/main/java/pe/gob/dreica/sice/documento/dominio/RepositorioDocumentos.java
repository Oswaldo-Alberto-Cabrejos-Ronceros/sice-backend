package pe.gob.dreica.sice.documento.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RepositorioDocumentos extends JpaRepository<Documento, UUID> {

    @EntityGraph(attributePaths = "versiones")
    List<Documento> findByExpedienteIdOrderByCreadoEn(UUID expedienteId);

    Optional<Documento> findByExpedienteIdAndRequisitoCodigo(UUID expedienteId, String requisitoCodigo);

    @Query("select v from VersionDocumento v join fetch v.documento d where v.id = :versionId and d.expedienteId = :expedienteId")
    Optional<VersionDocumento> buscarVersion(UUID expedienteId, UUID versionId);

    @Query("""
            select distinct d.expedienteId from VersionDocumento v join v.documento d
            where v.sha256 = :sha256 and d.expedienteId <> :expedienteId and d.generado = false
            """)
    List<UUID> expedientesConHash(String sha256, UUID expedienteId);
}
