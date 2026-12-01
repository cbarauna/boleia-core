package br.com.boleia.core.domain.driver;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Consultas já filtradas pela empresa atual (discriminador do Hibernate). */
public interface DriverRepository {

    void save(Driver driver);

    Optional<Driver> findById(UUID id);

    boolean existsById(UUID id);

    long count();

    List<Driver> search(String query, int page, int size);
}
