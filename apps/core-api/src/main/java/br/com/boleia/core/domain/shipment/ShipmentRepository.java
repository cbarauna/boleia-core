package br.com.boleia.core.domain.shipment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShipmentRepository {

    void save(Shipment shipment);

    Optional<Shipment> findById(UUID id);

    List<Shipment> findAll();
}
