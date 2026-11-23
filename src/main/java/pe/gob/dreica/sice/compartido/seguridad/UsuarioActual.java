package pe.gob.dreica.sice.compartido.seguridad;

import java.util.Set;
import java.util.UUID;

/** Identidad del usuario autenticado, tomada de los claims del JWT. */
public record UsuarioActual(UUID id, String dni, String nombre, Set<String> roles, Set<String> permisos) {

    public boolean tienePermiso(String permiso) {
        return permisos.contains(permiso);
    }

    public boolean tieneRol(String rol) {
        return roles.contains(rol);
    }
}
