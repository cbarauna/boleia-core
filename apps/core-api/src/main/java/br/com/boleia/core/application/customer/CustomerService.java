package br.com.boleia.core.application.customer;

import br.com.boleia.core.application.shared.ConflictException;
import br.com.boleia.core.application.shared.ResourceNotFoundException;
import br.com.boleia.core.domain.customer.Customer;
import br.com.boleia.core.domain.customer.CustomerRepository;
import br.com.boleia.core.infrastructure.tenant.TenantContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class CustomerService {

    @Inject
    CustomerRepository customerRepository;

    @Inject
    TenantContext tenantContext;

    @Transactional
    public Customer create(String name, String document, String email, String phone) {
        Customer customer = Customer.create(tenantContext.requireCurrentTenant(), name, document, email, phone);
        ensureDocumentIsFree(customer);
        customerRepository.save(customer);
        return customer;
    }

    @Transactional
    public Customer update(UUID id, String name, String document, String email, String phone) {
        Customer current = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente não encontrado"));
        Customer updated = current.update(name, document, email, phone);
        ensureDocumentIsFree(updated);
        customerRepository.save(updated);
        return updated;
    }

    @Transactional
    public Optional<Customer> findById(UUID id) {
        return customerRepository.findById(id);
    }

    @Transactional
    public List<Customer> search(String query, int page, int size) {
        return customerRepository.search(query, page, size);
    }

    private void ensureDocumentIsFree(Customer customer) {
        if (customer.document() == null) {
            return;
        }
        customerRepository.findByDocument(customer.document().value())
                .filter(other -> !other.id().equals(customer.id()))
                .ifPresent(other -> {
                    throw new ConflictException("Já existe um cliente com este documento");
                });
    }
}
