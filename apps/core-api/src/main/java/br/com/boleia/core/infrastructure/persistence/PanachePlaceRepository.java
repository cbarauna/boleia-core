package br.com.boleia.core.infrastructure.persistence;

import br.com.boleia.core.domain.place.Place;
import br.com.boleia.core.domain.place.PlaceRepository;
import br.com.boleia.core.domain.place.State;
import io.quarkus.panache.common.Page;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class PanachePlaceRepository implements PlaceRepository {

    @Inject
    PlaceEntityPanacheRepo panacheRepo;

    @Override
    public void save(Place place) {
        PlaceEntity entity = panacheRepo.find("id", place.id()).firstResultOptional().orElseGet(PlaceEntity::new);
        entity.id = place.id();
        entity.companyId = place.companyId().toString();
        entity.label = place.label();
        entity.zipCode = place.zipCode();
        entity.street = place.street();
        entity.number = place.number();
        entity.complement = place.complement();
        entity.district = place.district();
        entity.city = place.city();
        entity.state = place.state().name();
        entity.latitude = place.latitude();
        entity.longitude = place.longitude();
        panacheRepo.persist(entity);
    }

    // Consulta com o filtro da empresa; veja PanacheCustomerRepository.
    @Override
    public Optional<Place> findById(UUID id) {
        return panacheRepo.find("id", id).firstResultOptional().map(this::toDomain);
    }

    @Override
    public boolean existsById(UUID id) {
        return panacheRepo.count("id", id) > 0;
    }

    @Override
    public List<Place> search(String query, int page, int size) {
        Sort sort = Sort.by("city").and("street");
        if (query == null || query.isBlank()) {
            return panacheRepo.findAll(sort).page(Page.of(page, size)).list().stream().map(this::toDomain).toList();
        }
        String like = "%" + query.strip().toLowerCase(Locale.ROOT) + "%";
        String zip = query.replaceAll("\\D", "");
        return panacheRepo.find(
                        "lower(label) like ?1 or lower(street) like ?1 or lower(city) like ?1 or zipCode = ?2",
                        sort, like, zip)
                .page(Page.of(page, size)).list()
                .stream().map(this::toDomain).toList();
    }

    private Place toDomain(PlaceEntity e) {
        return new Place(e.id, UUID.fromString(e.companyId), e.label, e.zipCode, e.street, e.number, e.complement,
                e.district, e.city, State.valueOf(e.state), e.latitude, e.longitude);
    }
}
