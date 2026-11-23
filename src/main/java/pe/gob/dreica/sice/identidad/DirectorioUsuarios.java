package pe.gob.dreica.sice.identidad;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Consulta de usuarios para otros módulos (sin exponer credenciales ni la entidad JPA). */
public interface DirectorioUsuarios {

    Optional<ResumenUsuario> porId(UUID id);

    Optional<ResumenUsuario> porDni(String dni);

    Map<UUID, ResumenUsuario> porIds(Collection<UUID> ids);

    record ResumenUsuario(UUID id, String dni, String nombreCompleto, UUID unidadOrganicaId, String correo,
            String celular) {
    }
}
