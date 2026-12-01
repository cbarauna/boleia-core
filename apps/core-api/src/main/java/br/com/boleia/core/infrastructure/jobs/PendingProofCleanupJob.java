package br.com.boleia.core.infrastructure.jobs;

import br.com.boleia.core.application.proof.ProofStorage;
import io.quarkus.logging.Log;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Limpa uploads abandonados (ADR-019): comprovante pedido e nunca confirmado depois do prazo.
 * Apaga o objeto do bucket, se chegou a existir, e depois a linha. Se o aparelho ainda tiver o
 * arquivo, ele pede de novo com o mesmo id e o comprovante recomeça.
 *
 * <p>SQL nativo de propósito: manutenção de todas as empresas (como LocationRetentionJob).
 */
@ApplicationScoped
public class PendingProofCleanupJob {

    private static final int BATCH = 500;

    @Inject
    EntityManager entityManager;

    @Inject
    ProofStorage storage;

    @ConfigProperty(name = "boleia.storage.pending-proof-hours", defaultValue = "48")
    int pendingHours;

    @Scheduled(cron = "0 0 4 * * ?", identity = "limpeza-comprovantes-pendentes")
    void scheduled() {
        int removed = purge(Instant.now());
        if (removed > 0) {
            Log.infof("Comprovantes: %d uploads abandonados removidos", removed);
        }
    }

    @Transactional
    public int purge(Instant now) {
        @SuppressWarnings("unchecked")
        List<Object[]> stale = entityManager.createNativeQuery("""
                        select cast(id as varchar), object_key from delivery_proofs
                         where status = 'PENDENTE' and requested_at < :limite
                         order by requested_at
                         limit :lote
                         for update skip locked
                        """)
                .setParameter("limite", now.minus(Duration.ofHours(pendingHours)))
                .setParameter("lote", BATCH)
                .getResultList();
        for (Object[] row : stale) {
            // Bucket primeiro: se falhar, a linha fica e a próxima execução tenta de novo.
            storage.delete((String) row[1]);
            entityManager.createNativeQuery("delete from delivery_proofs where id = cast(:id as uuid)")
                    .setParameter("id", row[0])
                    .executeUpdate();
        }
        return stale.size();
    }
}
