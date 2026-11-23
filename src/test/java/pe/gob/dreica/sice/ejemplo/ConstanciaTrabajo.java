package pe.gob.dreica.sice.ejemplo;

import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.tramite.spi.ContextoTransicion;
import pe.gob.dreica.sice.tramite.spi.DefinicionProceso;
import pe.gob.dreica.sice.tramite.spi.EfectoTransicion;
import pe.gob.dreica.sice.tramite.spi.GuardaTransicion;
import pe.gob.dreica.sice.tramite.spi.ResultadoGuarda;

/** Paso 2 de la guía: registrar el proceso y sus reglas. Todo se descubre por {@code codigoTipoTramite()}. */
public final class ConstanciaTrabajo {

    public static final String TIPO = "CONSTANCIA_TRABAJO";
    static final Pattern NUMERO = Pattern.compile("\\b(\\d{1,5}-\\d{4})\\b");

    private ConstanciaTrabajo() {
    }

    @Component
    static class Definicion implements DefinicionProceso {

        @Override
        public String codigoTipoTramite() {
            return TIPO;
        }

        @Override
        public Set<String> hitosMedibles() {
            return Set.of("SOLICITUD", "EMISION");
        }
    }

    /** Regla propia: no se emite la constancia sin su número correlativo en el comentario. */
    @Component
    static class NumeroObligatorio implements GuardaTransicion {

        @Override
        public String codigoTipoTramite() {
            return TIPO;
        }

        @Override
        public String codigoAccion() {
            return "EMITIR";
        }

        @Override
        public ResultadoGuarda evaluar(ContextoTransicion contexto) {
            return contexto.comentario() != null && NUMERO.matcher(contexto.comentario()).find()
                    ? ResultadoGuarda.permitir()
                    : ResultadoGuarda.bloquear("Indique el número de la constancia en el comentario (p. ej. 125-2026).");
        }
    }

    /** Efecto: deja el número de la constancia en el evento de la bitácora de esta transición. */
    @Component
    static class RegistrarNumero implements EfectoTransicion {

        @Override
        public String codigoTipoTramite() {
            return TIPO;
        }

        @Override
        public String codigoAccion() {
            return "EMITIR";
        }

        @Override
        public void aplicar(ContextoTransicion contexto) {
            var m = NUMERO.matcher(contexto.comentario());
            if (m.find()) {
                contexto.datosAuditoria().put("numeroConstancia", m.group(1));
            }
        }
    }
}
