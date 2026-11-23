package pe.gob.dreica.sice.auditoria.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class CalculadoraHashTest {

    private static final Instant T = Instant.parse("2026-10-18T15:00:00.123456Z");
    private static final UUID ACTOR = UUID.fromString("00000000-0000-4000-8000-0000000000aa");

    private static EventoAuditoria evento(long secuencia, String datos, String hashPrevio) {
        return new EventoAuditoria(secuencia, T, ACTOR, "COMITE", "10.0.0.1", "TRANSICION_OBSERVAR", "EXPEDIENTE",
                "DREI-2026-TG-000001", null, "E4", datos, hashPrevio);
    }

    @Test
    void elHashEsDeterministaYDe64Caracteres() {
        var a = evento(1, "{\"x\":1}", CalculadoraHash.HASH_GENESIS);
        var b = evento(1, "{\"x\":1}", CalculadoraHash.HASH_GENESIS);
        assertThat(a.getHash()).hasSize(64).isEqualTo(b.getHash());
    }

    @Test
    void cualquierCambioAlteraElHash() {
        String base = evento(1, "{\"x\":1}", CalculadoraHash.HASH_GENESIS).getHash();
        assertThat(evento(1, "{\"x\":2}", CalculadoraHash.HASH_GENESIS).getHash()).isNotEqualTo(base);
        assertThat(evento(2, "{\"x\":1}", CalculadoraHash.HASH_GENESIS).getHash()).isNotEqualTo(base);
        assertThat(evento(1, "{\"x\":1}", "f".repeat(64)).getHash()).isNotEqualTo(base);
    }

    @Test
    void cadaEslabonDependeDelAnterior() {
        var primero = evento(1, "{}", CalculadoraHash.HASH_GENESIS);
        var segundo = evento(2, "{}", primero.getHash());
        var segundoConOtroPrevio = evento(2, "{}", evento(1, "{\"alterado\":true}", CalculadoraHash.HASH_GENESIS).getHash());
        assertThat(segundo.getHash()).isNotEqualTo(segundoConOtroPrevio.getHash());
        assertThat(CalculadoraHash.calcular(segundo)).isEqualTo(segundo.getHash());
    }
}
