package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RepositorioPostulaciones extends JpaRepository<Postulacion, UUID> {
    Optional<Postulacion> findByConvocatoriaIdAndUsuarioId(UUID convocatoriaId, UUID usuarioId);

    List<Postulacion> findByUsuarioIdOrderByInscritoEnDesc(UUID usuarioId);

    Optional<Postulacion> findByExpedienteId(UUID expedienteId);

    Optional<Postulacion> findByCodigoExpediente(String codigo);

    Optional<Postulacion> findByConvocatoriaIdAndDni(UUID convocatoriaId, String dni);

    List<Postulacion> findByConvocatoriaIdOrderByInscritoEn(UUID convocatoriaId);

    List<Postulacion> findByConvocatoriaIdAndEstadoExpedienteIn(UUID convocatoriaId, Collection<String> estados);

    long countByConvocatoriaId(UUID convocatoriaId);

    @Query("""
            select count(p) from Postulacion p
            where p.convocatoriaId = :convocatoriaId and p.id <> :id and (p.celular = :celular or lower(p.correo) = lower(:correo))
            """)
    long contarMismoContacto(UUID convocatoriaId, UUID id, String celular, String correo);

    @Query("select p.estadoExpediente, count(p) from Postulacion p where p.convocatoriaId = :convocatoriaId group by p.estadoExpediente")
    List<Object[]> contarPorEstado(UUID convocatoriaId);
}
