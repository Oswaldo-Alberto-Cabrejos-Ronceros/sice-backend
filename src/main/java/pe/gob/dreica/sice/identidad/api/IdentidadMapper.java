package pe.gob.dreica.sice.identidad.api;

import java.util.List;
import java.util.Set;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import pe.gob.dreica.sice.identidad.dominio.Consentimiento;
import pe.gob.dreica.sice.identidad.dominio.Permiso;
import pe.gob.dreica.sice.identidad.dominio.Rol;
import pe.gob.dreica.sice.identidad.dominio.Usuario;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.ConsentimientoDto;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.PerfilDto;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.PermisoDto;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.RolDto;
import pe.gob.dreica.sice.identidad.api.DtosIdentidad.UsuarioDto;

@Mapper
interface IdentidadMapper {

    @Mapping(target = "roles", expression = "java(lista(usuario.codigosRol()))")
    @Mapping(target = "permisos", expression = "java(lista(usuario.permisos()))")
    PerfilDto perfil(Usuario usuario);

    @Mapping(target = "roles", expression = "java(lista(usuario.codigosRol()))")
    UsuarioDto usuario(Usuario usuario);

    @Mapping(target = "permisos",
            expression = "java(rol.getPermisos().stream().map(Permiso::getCodigo).sorted().toList())")
    RolDto rol(Rol rol);

    PermisoDto permiso(Permiso permiso);

    ConsentimientoDto consentimiento(Consentimiento consentimiento);

    default List<String> lista(Set<String> valores) {
        return List.copyOf(valores);
    }
}
