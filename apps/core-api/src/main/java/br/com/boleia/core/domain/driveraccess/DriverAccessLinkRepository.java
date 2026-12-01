package br.com.boleia.core.domain.driveraccess;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Sem o discriminador do Hibernate: a troca do código acontece antes de saber a empresa.
 * Métodos que listam links recebem o companyId e filtram por ele.
 */
public interface DriverAccessLinkRepository {

    void save(DriverAccessLink link);

    Optional<DriverAccessLink> findByCodeHash(String codeHash);

    Optional<DriverAccessLink> findById(UUID id);

    List<DriverAccessLink> findByTrip(UUID companyId, UUID tripId);
}
