package br.com.boleia.core.domain.user;

import java.util.Optional;

/**
 * Usuários não passam pelo discriminador do Hibernate (o login busca o e-mail em todas as empresas).
 * Qualquer método novo aqui que liste usuários precisa receber o companyId e filtrar por ele.
 */
public interface UserRepository {

    void save(User user);

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
