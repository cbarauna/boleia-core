package br.com.boleia.core.domain.shared;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.UUID;

/**
 * Gera identificadores UUID versão 7 (RFC 9562).
 *
 * <p>Os primeiros 48 bits são o horário em milissegundos: os IDs saem em ordem de criação,
 * e as inserções vão para o fim do índice da chave primária em vez de espalhar páginas
 * pelo B-tree, como acontece com o UUID v4. O resto é aleatório (SecureRandom).
 *
 * <p>Dentro do mesmo milissegundo, os 12 bits de {@code rand_a} viram um contador
 * (método 1 da seção 6.2 da RFC), para que IDs gerados nesta JVM sejam sempre crescentes.
 * Se o contador estourar ou o relógio voltar, o horário usado avança 1 ms artificialmente.
 * Entre réplicas diferentes não há essa garantia: a ordem é só aproximada, pelo relógio.
 *
 * <p>O ID revela quando o registro foi criado. Por isso o rastreio público usa o código
 * de rastreio, nunca o ID.
 */
public final class Ids {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int COUNTER_BITS = 12;
    private static final int MAX_COUNTER = (1 << COUNTER_BITS) - 1;

    private static final Ids DEFAULT = new Ids(Clock.systemUTC());

    private final Clock clock;
    private long lastMillis = -1;
    private int counter;

    Ids(Clock clock) {
        this.clock = clock;
    }

    /** Novo UUID v7. */
    public static UUID newId() {
        return DEFAULT.next();
    }

    synchronized UUID next() {
        long now = clock.millis();
        if (now > lastMillis) {
            lastMillis = now;
            // Começa na metade inferior do contador: sobra espaço para crescer no mesmo ms.
            counter = RANDOM.nextInt(1 << (COUNTER_BITS - 1));
        } else if (counter < MAX_COUNTER) {
            counter++;
        } else {
            lastMillis++;
            counter = RANDOM.nextInt(1 << (COUNTER_BITS - 1));
        }

        long msb = (lastMillis & 0xFFFF_FFFF_FFFFL) << 16
                | 0x7000L                      // versão 7
                | counter;
        long lsb = (RANDOM.nextLong() & 0x3FFF_FFFF_FFFF_FFFFL)
                | 0x8000_0000_0000_0000L;      // variante RFC (bits 10)
        return new UUID(msb, lsb);
    }
}
