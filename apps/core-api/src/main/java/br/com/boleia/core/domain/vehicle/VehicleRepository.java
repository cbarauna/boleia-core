package br.com.boleia.core.domain.vehicle;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Consultas já filtradas pela empresa atual (discriminador do Hibernate). */
public interface VehicleRepository {

    void save(Vehicle vehicle);

    Optional<Vehicle> findById(UUID id);

    boolean existsById(UUID id);

    Optional<Vehicle> findByPlate(String plate);

    List<Vehicle> list(int page, int size);
}
