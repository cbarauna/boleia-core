package br.com.boleia.core.domain.place;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Consultas já filtradas pela empresa atual (discriminador do Hibernate). */
public interface PlaceRepository {

    void save(Place place);

    Optional<Place> findById(UUID id);

    boolean existsById(UUID id);

    /** Busca por parte do rótulo, logradouro, cidade ou pelo CEP; ordenado por cidade. */
    List<Place> search(String query, int page, int size);
}
