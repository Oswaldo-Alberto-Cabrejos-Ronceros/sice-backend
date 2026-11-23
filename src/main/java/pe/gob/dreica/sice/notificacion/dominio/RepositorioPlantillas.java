package pe.gob.dreica.sice.notificacion.dominio;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioPlantillas extends JpaRepository<PlantillaNotificacion, UUID> {

    Optional<PlantillaNotificacion> findFirstByTipoTramiteAndEventoAndActivaTrue(String tipoTramite, String evento);

    Optional<PlantillaNotificacion> findFirstByTipoTramiteIsNullAndEventoAndActivaTrue(String evento);
}
