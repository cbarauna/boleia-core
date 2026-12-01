package br.com.boleia.core.application.vehicle;

import br.com.boleia.core.application.shared.ConflictException;
import br.com.boleia.core.application.shared.ResourceNotFoundException;
import br.com.boleia.core.domain.vehicle.Vehicle;
import br.com.boleia.core.domain.vehicle.VehicleRepository;
import br.com.boleia.core.domain.vehicle.VehicleType;
import br.com.boleia.core.infrastructure.tenant.TenantContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class VehicleService {

    @Inject
    VehicleRepository vehicleRepository;

    @Inject
    TenantContext tenantContext;

    @Transactional
    public Vehicle create(String plate, VehicleType type) {
        Vehicle vehicle = Vehicle.create(tenantContext.requireCurrentTenant(), plate, type);
        ensurePlateIsFree(vehicle);
        vehicleRepository.save(vehicle);
        return vehicle;
    }

    @Transactional
    public Vehicle update(UUID id, String plate, VehicleType type) {
        Vehicle updated = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Veículo não encontrado"))
                .update(plate, type);
        ensurePlateIsFree(updated);
        vehicleRepository.save(updated);
        return updated;
    }

    @Transactional
    public Optional<Vehicle> findById(UUID id) {
        return vehicleRepository.findById(id);
    }

    @Transactional
    public List<Vehicle> list(int page, int size) {
        return vehicleRepository.list(page, size);
    }

    private void ensurePlateIsFree(Vehicle vehicle) {
        vehicleRepository.findByPlate(vehicle.plate())
                .filter(other -> !other.id().equals(vehicle.id()))
                .ifPresent(other -> {
                    throw new ConflictException("Já existe um veículo com a placa " + vehicle.plate());
                });
    }
}
