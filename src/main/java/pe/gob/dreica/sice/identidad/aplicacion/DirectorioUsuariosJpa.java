package pe.gob.dreica.sice.identidad.aplicacion;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.identidad.DirectorioUsuarios;
import pe.gob.dreica.sice.identidad.dominio.RepositorioUsuarios;
import pe.gob.dreica.sice.identidad.dominio.Usuario;

@Service
@Transactional(readOnly = true)
class DirectorioUsuariosJpa implements DirectorioUsuarios {

    private final RepositorioUsuarios usuarios;

    DirectorioUsuariosJpa(RepositorioUsuarios usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public Optional<ResumenUsuario> porId(UUID id) {
        return usuarios.findById(id).map(DirectorioUsuariosJpa::resumen);
    }

    @Override
    public Optional<ResumenUsuario> porDni(String dni) {
        return usuarios.findByDni(dni).map(DirectorioUsuariosJpa::resumen);
    }

    @Override
    public Map<UUID, ResumenUsuario> porIds(Collection<UUID> ids) {
        return usuarios.findAllById(ids).stream()
                .map(DirectorioUsuariosJpa::resumen)
                .collect(Collectors.toMap(ResumenUsuario::id, Function.identity()));
    }

    private static ResumenUsuario resumen(Usuario u) {
        return new ResumenUsuario(u.getId(), u.getDni(), u.nombreCompleto(), u.getUnidadOrganicaId(), u.getCorreo(),
                u.getCelular());
    }
}
