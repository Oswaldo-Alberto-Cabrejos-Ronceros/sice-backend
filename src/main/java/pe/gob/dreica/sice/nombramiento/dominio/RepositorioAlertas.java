package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioAlertas extends JpaRepository<Alerta, UUID> {
    List<Alerta> findByPostulacionIdOrderByCreadaEnDesc(UUID postulacionId);

    long countByPostulacionIdAndEstado(UUID postulacionId, Alerta.Estado estado);

    boolean existsByPostulacionIdAndTipoAndRequisitoCodigoAndEstado(UUID postulacionId, Alerta.Tipo tipo,
            String requisitoCodigo, Alerta.Estado estado);
}
