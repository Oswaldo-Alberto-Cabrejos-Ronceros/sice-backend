package pe.gob.dreica.sice.identidad;

import java.util.Collection;
import java.util.Set;

/** Permite a otros módulos validar que los permisos que configuran existen. */
public interface CatalogoPermisos {

    /** Devuelve los códigos de la colección que NO existen. */
    Set<String> inexistentes(Collection<String> codigos);
}
