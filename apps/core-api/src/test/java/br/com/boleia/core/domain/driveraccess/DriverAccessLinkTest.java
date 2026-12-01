package br.com.boleia.core.domain.driveraccess;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DriverAccessLinkTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    @Test
    void valeAteOFimDoDiaSeguinteNoFusoDaOperacao() {
        // 01/12 às 23:30 em São Paulo (02:30 UTC do dia 02): vale até 03/12 00:00 em São Paulo.
        Instant agora = Instant.parse("2026-12-02T02:30:00Z");
        DriverAccessLink link = DriverAccessLink.issue(UUID.randomUUID(), UUID.randomUUID(), agora, SAO_PAULO).link();
        assertEquals(Instant.parse("2026-12-03T03:00:00Z"), link.expiresAt());
        assertTrue(link.isActive(Instant.parse("2026-12-03T02:59:59Z")));
        assertFalse(link.isActive(Instant.parse("2026-12-03T03:00:00Z")));
    }

    @Test
    void guardaSoOHashDoCodigo() {
        DriverAccessLink.Issued issued = DriverAccessLink.issue(UUID.randomUUID(), UUID.randomUUID(), Instant.now(), SAO_PAULO);
        assertEquals(43, issued.code().length(), "32 bytes em base64url sem preenchimento");
        assertNotEquals(issued.code(), issued.link().codeHash());
        assertEquals(DriverAccessLink.hash(issued.code()), issued.link().codeHash());
        assertEquals(64, issued.link().codeHash().length());
    }

    @Test
    void linkRevogadoDeixaDeValer() {
        Instant agora = Instant.now();
        DriverAccessLink link = DriverAccessLink.issue(UUID.randomUUID(), UUID.randomUUID(), agora, SAO_PAULO).link();
        assertTrue(link.isActive(agora));
        assertFalse(link.revoke(agora).isActive(agora));
    }
}
