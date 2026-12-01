package br.com.boleia.core.domain.shared;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IdsTest {

    @Test
    void geraUuidVersao7ComVarianteRfc() {
        UUID id = Ids.newId();
        assertEquals(7, id.version());
        assertEquals(2, id.variant());
    }

    @Test
    void guardaOHorarioDeCriacaoNosPrimeiros48Bits() {
        Instant instante = Instant.parse("2026-12-01T12:00:00.123Z");
        UUID id = new Ids(Clock.fixed(instante, ZoneOffset.UTC)).next();
        assertEquals(instante.toEpochMilli(), id.getMostSignificantBits() >>> 16);
    }

    @Test
    void idsSaemEmOrdemCrescenteMesmoNoMesmoMilissegundo() {
        // Relógio parado: força o contador a estourar e o horário a avançar artificialmente.
        Ids ids = new Ids(Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC));
        Set<UUID> vistos = new HashSet<>();
        UUID anterior = ids.next();
        vistos.add(anterior);
        for (int i = 0; i < 20_000; i++) {
            UUID atual = ids.next();
            // O texto do UUID ordena igual aos bytes; é a ordem que o Postgres usa no tipo uuid.
            assertTrue(atual.toString().compareTo(anterior.toString()) > 0, "fora de ordem na iteração " + i);
            assertTrue(vistos.add(atual), "ID repetido");
            anterior = atual;
        }
    }
}
