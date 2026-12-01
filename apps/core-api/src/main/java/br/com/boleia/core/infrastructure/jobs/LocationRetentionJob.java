package br.com.boleia.core.infrastructure.jobs;

import io.quarkus.logging.Log;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.Duration;
import java.time.Instant;

/**
 * Retenção de localização (LGPD): apaga latitude, longitude e precisão das ações do motorista
 * com mais de 90 dias. A ação continua registrada (o que foi feito e quando); só sai o "onde".
 *
 * <p>SQL nativo de propósito: é manutenção de todas as empresas, e consultas HQL passariam pelo
 * filtro de empresa do Hibernate (ADR-005 permite SQL nativo com o motivo explícito).
 * Com várias réplicas, todas rodam o mesmo UPDATE; o resultado é o mesmo (idempotente).
 */
@ApplicationScoped
public class LocationRetentionJob {

    @Inject
    EntityManager entityManager;

    @ConfigProperty(name = "boleia.retention.location-days", defaultValue = "90")
    int retentionDays;

    @Scheduled(cron = "0 30 3 * * ?", identity = "retencao-localizacao")
    void scheduled() {
        int cleared = purge(Instant.now());
        if (cleared > 0) {
            Log.infof("Retenção LGPD: localização apagada de %d ações com mais de %d dias", cleared, retentionDays);
        }
    }

    @Transactional
    public int purge(Instant now) {
        return entityManager.createNativeQuery("""
                        update driver_actions
                           set latitude = null, longitude = null, accuracy_m = null
                         where received_at < :limite
                           and (latitude is not null or longitude is not null or accuracy_m is not null)
                        """)
                .setParameter("limite", now.minus(Duration.ofDays(retentionDays)))
                .executeUpdate();
    }
}
