package br.com.boleia.core.infrastructure.persistence;

import br.com.boleia.core.domain.vehicle.Vehicle;
import br.com.boleia.core.domain.vehicle.VehicleRepository;
import br.com.boleia.core.domain.vehicle.VehicleType;
import io.quarkus.panache.common.Page;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class PanacheVehicleRepository implements VehicleRepository {

    @Inject
    VehicleEntityPanacheRepo panacheRepo;

    @Override
    public void save(Vehicle vehicle) {
        VehicleEntity e = panacheRepo.find("id", vehicle.id()).firstResultOptional().orElseGet(VehicleEntity::new);
        e.id = vehicle.id();
        e.companyId = vehicle.companyId().toString();
        e.plate = vehicle.plate();
        e.type = vehicle.type().name();
        panacheRepo.persist(e);
    }

    @Override
    public Optional<Vehicle> findById(UUID id) {
        return panacheRepo.find("id", id).firstResultOptional().map(this::toDomain);
    }

    @Override
    public boolean existsById(UUID id) {
        return panacheRepo.count("id", id) > 0;
    }

    @Override
    public Optional<Vehicle> findByPlate(String plate) {
        return panacheRepo.find("plate", plate).firstResultOptional().map(this::toDomain);
    }

    @Override
    public List<Vehicle> list(int page, int size) {
        return panacheRepo.findAll(Sort.by("plate")).page(Page.of(page, size)).list().stream().map(this::toDomain).toList();
    }

    private Vehicle toDomain(VehicleEntity e) {
        return new Vehicle(e.id, UUID.fromString(e.companyId), e.plate, VehicleType.valueOf(e.type));
    }
}
