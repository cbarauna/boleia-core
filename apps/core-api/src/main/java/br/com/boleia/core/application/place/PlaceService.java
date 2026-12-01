package br.com.boleia.core.application.place;

import br.com.boleia.core.application.shared.ResourceNotFoundException;
import br.com.boleia.core.domain.place.Place;
import br.com.boleia.core.domain.place.PlaceRepository;
import br.com.boleia.core.infrastructure.tenant.TenantContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class PlaceService {

    @Inject
    PlaceRepository placeRepository;

    @Inject
    TenantContext tenantContext;

    @Transactional
    public Place create(PlaceData data) {
        Place place = Place.create(tenantContext.requireCurrentTenant(), data.label(), data.zipCode(), data.street(),
                data.number(), data.complement(), data.district(), data.city(), data.state(),
                data.latitude(), data.longitude());
        placeRepository.save(place);
        return place;
    }

    @Transactional
    public Place update(UUID id, PlaceData data) {
        Place updated = placeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Local não encontrado"))
                .update(data.label(), data.zipCode(), data.street(), data.number(), data.complement(),
                        data.district(), data.city(), data.state(), data.latitude(), data.longitude());
        placeRepository.save(updated);
        return updated;
    }

    @Transactional
    public Optional<Place> findById(UUID id) {
        return placeRepository.findById(id);
    }

    @Transactional
    public List<Place> search(String query, int page, int size) {
        return placeRepository.search(query, page, size);
    }

    public record PlaceData(String label, String zipCode, String street, String number, String complement,
                            String district, String city, String state, Double latitude, Double longitude) {
    }
}
