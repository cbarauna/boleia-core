package br.com.boleia.core.domain.customer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Consultas já filtradas pela empresa atual (discriminador do Hibernate). */
public interface CustomerRepository {

    void save(Customer customer);

    Optional<Customer> findById(UUID id);

    boolean existsById(UUID id);

    /** Outro cliente da empresa com o mesmo documento, se houver. */
    Optional<Customer> findByDocument(String documentValue);

    /** Busca por parte do nome ou pelo documento; ordenado por nome. */
    List<Customer> search(String query, int page, int size);
}
