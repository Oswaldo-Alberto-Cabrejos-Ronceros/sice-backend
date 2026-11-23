package pe.gob.dreica.sice.identidad.aplicacion;

import java.time.Instant;

import pe.gob.dreica.sice.identidad.dominio.Usuario;

/** Puerto de salida: firma el token de acceso. La implementación usa JWT RS256. */
public interface EmisorTokens {

    TokenAcceso emitir(Usuario usuario, Instant ahora);

    record TokenAcceso(String valor, Instant expiraEn) {
    }
}
