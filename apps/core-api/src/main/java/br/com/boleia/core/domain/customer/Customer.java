package br.com.boleia.core.domain.customer;

import br.com.boleia.core.domain.shared.Document;
import br.com.boleia.core.domain.shared.DomainValidationException;
import br.com.boleia.core.domain.shared.Ids;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Embarcador ou destinatário de uma entrega. O documento é opcional (um destinatário pessoa
 * física pode não informar), mas, quando existe, é único dentro da empresa.
 */
public record Customer(
        UUID id,
        UUID companyId,
        String name,
        Document document,
        String email,
        String phone
) {

    public Customer {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(companyId, "companyId");
        name = required(name, "Nome do cliente é obrigatório");
        email = blankToNull(email);
        if (email != null) {
            email = email.toLowerCase(Locale.ROOT);
            if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
                throw new DomainValidationException("E-mail inválido");
            }
        }
        phone = blankToNull(phone);
        if (phone != null) {
            phone = phone.replaceAll("[^0-9+]", "");
            if (!phone.matches("\\+?\\d{10,13}")) {
                throw new DomainValidationException("Telefone deve ter DDD e número (10 a 13 dígitos)");
            }
        }
    }

    public static Customer create(UUID companyId, String name, String document, String email, String phone) {
        return new Customer(Ids.newId(), companyId, name, parseOptional(document), email, phone);
    }

    public Customer update(String name, String document, String email, String phone) {
        return new Customer(id, companyId, name, parseOptional(document), email, phone);
    }

    private static Document parseOptional(String document) {
        return document == null || document.isBlank() ? null : Document.parse(document);
    }

    static String required(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException(message);
        }
        return value.strip();
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
