package br.com.boleia.core.domain.trip;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Consultas já filtradas pela empresa atual (discriminador do Hibernate). */
public interface TripRepository {

    void save(Trip trip);

    Optional<Trip> findById(UUID id);

    /**
     * Trava a viagem até o fim da transação (SELECT ... FOR UPDATE) e a carrega.
     * Serializa as ações do motorista na mesma viagem.
     */
    Optional<Trip> findByIdForUpdate(UUID id);

    /** Viagens por data (opcional) e status (opcional), da mais recente para a mais antiga. */
    List<Trip> search(LocalDate date, TripStatus status, int page, int size);

    /**
     * Viagens não finalizadas, exceto a informada, que tenham parada do tipo dado para a entrega.
     * Serve para impedir que a mesma entrega seja coletada ou entregue em duas viagens abertas.
     */
    List<UUID> findOpenTripsWithStop(UUID shipmentId, StopType type, UUID exceptTripId);
}
