package pe.gob.dreica.sice.auditoria.dominio;

import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;

import pe.gob.dreica.sice.compartido.hash.Hashes;

/**
 * hash = SHA-256( secuencia | sello | actor | roles | ip | acción | tipo | recurso | expediente | hito | datos | hashPrevio ).
 * Cambiar cualquier campo, el orden o borrar un eslabón rompe la cadena desde ese punto.
 */
public final class CalculadoraHash {

    public static final String HASH_GENESIS = "0".repeat(64);
    private static final String SEPARADOR = "|";

    private CalculadoraHash() {
    }

    public static String calcular(EventoAuditoria e) {
        String material = String.join(SEPARADOR,
                Long.toString(e.getSecuencia()),
                DateTimeFormatter.ISO_INSTANT.format(e.getSelloTiempo()),
                texto(e.getActorId()),
                texto(e.getActorRoles()),
                texto(e.getIp()),
                e.getAccion(),
                e.getTipoRecurso(),
                texto(e.getRecursoId()),
                texto(e.getExpedienteId()),
                texto(e.getHito()),
                e.getDatos(),
                e.getHashPrevio());
        return Hashes.sha256(material);
    }

    private static String texto(Object valor) {
        return valor instanceof UUID u ? u.toString() : Objects.toString(valor, "");
    }
}
