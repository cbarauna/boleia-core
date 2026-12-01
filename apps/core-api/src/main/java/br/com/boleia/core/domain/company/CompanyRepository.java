package br.com.boleia.core.domain.company;

import java.util.Optional;
import java.util.UUID;

public interface CompanyRepository {

    void save(Company company);

    Optional<Company> findById(UUID id);
}
