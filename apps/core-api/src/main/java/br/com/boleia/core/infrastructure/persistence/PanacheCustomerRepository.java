package br.com.boleia.core.infrastructure.persistence;

import br.com.boleia.core.domain.customer.Customer;
import br.com.boleia.core.domain.customer.CustomerRepository;
import br.com.boleia.core.domain.shared.Document;
import io.quarkus.panache.common.Page;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class PanacheCustomerRepository implements CustomerRepository {

    @Inject
    CustomerEntityPanacheRepo panacheRepo;

    @Override
    public void save(Customer customer) {
        CustomerEntity entity = panacheRepo.find("id", customer.id()).firstResultOptional()
                .orElseGet(CustomerEntity::new);
        entity.id = customer.id();
        entity.companyId = customer.companyId().toString();
        entity.name = customer.name();
        entity.document = customer.document() == null ? null : customer.document().value();
        entity.documentType = customer.document() == null ? null : customer.document().type().name();
        entity.email = customer.email();
        entity.phone = customer.phone();
        panacheRepo.persist(entity);
    }

    // find("id", ...) gera uma consulta com o filtro da empresa. Não dependemos do findById
    // por chave primária respeitar o tenant; o teste de isolamento cobre os dois cadastros.
    @Override
    public Optional<Customer> findById(UUID id) {
        return panacheRepo.find("id", id).firstResultOptional().map(this::toDomain);
    }

    @Override
    public boolean existsById(UUID id) {
        return panacheRepo.count("id", id) > 0;
    }

    @Override
    public Optional<Customer> findByDocument(String documentValue) {
        return panacheRepo.find("document", documentValue).firstResultOptional().map(this::toDomain);
    }

    @Override
    public List<Customer> search(String query, int page, int size) {
        if (query == null || query.isBlank()) {
            return panacheRepo.findAll(Sort.by("name")).page(Page.of(page, size)).list()
                    .stream().map(this::toDomain).toList();
        }
        String like = "%" + query.strip().toLowerCase(Locale.ROOT) + "%";
        String document = query.replaceAll("[\\s./-]", "").toUpperCase(Locale.ROOT);
        return panacheRepo.find("lower(name) like ?1 or document = ?2", Sort.by("name"), like, document)
                .page(Page.of(page, size)).list()
                .stream().map(this::toDomain).toList();
    }

    private Customer toDomain(CustomerEntity e) {
        Document document = e.document == null ? null : new Document(e.document, Document.Type.valueOf(e.documentType));
        return new Customer(e.id, UUID.fromString(e.companyId), e.name, document, e.email, e.phone);
    }
}
