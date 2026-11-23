package pe.gob.dreica.sice.identidad.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.identidad.dominio.Consentimiento;
import pe.gob.dreica.sice.identidad.dominio.Permiso;
import pe.gob.dreica.sice.identidad.dominio.Rol;
import pe.gob.dreica.sice.identidad.dominio.Usuario;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-11-22T21:29:56-0500",
    comments = "version: 1.6.3, compiler: javac, environment: Java 25.0.2 (Oracle Corporation)"
)
@Component
class IdentidadMapperImpl implements IdentidadMapper {

    @Override
    public DtosIdentidad.PerfilDto perfil(Usuario usuario) {
        if ( usuario == null ) {
            return null;
        }

        UUID id = null;
        String dni = null;
        String nombres = null;
        String apellidos = null;
        String correo = null;
        UUID unidadOrganicaId = null;

        id = usuario.getId();
        dni = usuario.getDni();
        nombres = usuario.getNombres();
        apellidos = usuario.getApellidos();
        correo = usuario.getCorreo();
        unidadOrganicaId = usuario.getUnidadOrganicaId();

        List<String> roles = lista(usuario.codigosRol());
        List<String> permisos = lista(usuario.permisos());

        DtosIdentidad.PerfilDto perfilDto = new DtosIdentidad.PerfilDto( id, dni, nombres, apellidos, correo, unidadOrganicaId, roles, permisos );

        return perfilDto;
    }

    @Override
    public DtosIdentidad.UsuarioDto usuario(Usuario usuario) {
        if ( usuario == null ) {
            return null;
        }

        UUID id = null;
        String dni = null;
        String nombres = null;
        String apellidos = null;
        String correo = null;
        String celular = null;
        boolean activo = false;
        Instant bloqueadoHasta = null;
        UUID unidadOrganicaId = null;
        Instant creadoEn = null;

        id = usuario.getId();
        dni = usuario.getDni();
        nombres = usuario.getNombres();
        apellidos = usuario.getApellidos();
        correo = usuario.getCorreo();
        celular = usuario.getCelular();
        activo = usuario.isActivo();
        bloqueadoHasta = usuario.getBloqueadoHasta();
        unidadOrganicaId = usuario.getUnidadOrganicaId();
        creadoEn = usuario.getCreadoEn();

        List<String> roles = lista(usuario.codigosRol());

        DtosIdentidad.UsuarioDto usuarioDto = new DtosIdentidad.UsuarioDto( id, dni, nombres, apellidos, correo, celular, activo, bloqueadoHasta, unidadOrganicaId, roles, creadoEn );

        return usuarioDto;
    }

    @Override
    public DtosIdentidad.RolDto rol(Rol rol) {
        if ( rol == null ) {
            return null;
        }

        UUID id = null;
        String codigo = null;
        String nombre = null;
        String descripcion = null;
        boolean sistema = false;

        id = rol.getId();
        codigo = rol.getCodigo();
        nombre = rol.getNombre();
        descripcion = rol.getDescripcion();
        sistema = rol.isSistema();

        List<String> permisos = rol.getPermisos().stream().map(Permiso::getCodigo).sorted().toList();

        DtosIdentidad.RolDto rolDto = new DtosIdentidad.RolDto( id, codigo, nombre, descripcion, sistema, permisos );

        return rolDto;
    }

    @Override
    public DtosIdentidad.PermisoDto permiso(Permiso permiso) {
        if ( permiso == null ) {
            return null;
        }

        String codigo = null;
        String descripcion = null;
        String modulo = null;

        codigo = permiso.getCodigo();
        descripcion = permiso.getDescripcion();
        modulo = permiso.getModulo();

        DtosIdentidad.PermisoDto permisoDto = new DtosIdentidad.PermisoDto( codigo, descripcion, modulo );

        return permisoDto;
    }

    @Override
    public DtosIdentidad.ConsentimientoDto consentimiento(Consentimiento consentimiento) {
        if ( consentimiento == null ) {
            return null;
        }

        UUID id = null;
        String finalidad = null;
        String versionTexto = null;
        String hashTexto = null;
        Instant otorgadoEn = null;
        Instant revocadoEn = null;

        id = consentimiento.getId();
        finalidad = consentimiento.getFinalidad();
        versionTexto = consentimiento.getVersionTexto();
        hashTexto = consentimiento.getHashTexto();
        otorgadoEn = consentimiento.getOtorgadoEn();
        revocadoEn = consentimiento.getRevocadoEn();

        DtosIdentidad.ConsentimientoDto consentimientoDto = new DtosIdentidad.ConsentimientoDto( id, finalidad, versionTexto, hashTexto, otorgadoEn, revocadoEn );

        return consentimientoDto;
    }
}
