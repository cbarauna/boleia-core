package br.com.boleia.core.application.auth;

import br.com.boleia.core.domain.company.Company;
import br.com.boleia.core.domain.company.CompanyRepository;
import br.com.boleia.core.domain.user.Role;
import br.com.boleia.core.domain.user.User;
import br.com.boleia.core.domain.user.UserRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.util.Optional;

@ApplicationScoped
public class AuthService {

    @Inject
    CompanyRepository companyRepository;

    @Inject
    UserRepository userRepository;

    @Inject
    PasswordHasher passwordHasher;

    @Inject
    TokenIssuer tokenIssuer;

    /** Cria a empresa e o usuário dono, e já devolve a sessão dele. */
    @Transactional
    public Session signUp(String companyName, String ownerName, String email, String password) {
        PasswordPolicy.validate(password);
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }
        Instant now = Instant.now();
        Company company = Company.create(companyName, now);
        companyRepository.save(company);

        User owner = User.create(company.id(), ownerName, email, passwordHasher.hash(password), Role.DONO, now);
        userRepository.save(owner);
        return openSession(owner, company);
    }

    /** Vazio quando o e-mail não existe ou a senha não confere: o chamador não distingue os dois casos. */
    @Transactional
    public Optional<Session> login(String email, String password) {
        Optional<User> user = userRepository.findByEmail(email);
        if (user.isEmpty()) {
            passwordHasher.simulateVerify(password);
            return Optional.empty();
        }
        if (!passwordHasher.verify(password, user.get().passwordHash())) {
            return Optional.empty();
        }
        Company company = companyRepository.findById(user.get().companyId()).orElseThrow();
        return Optional.of(openSession(user.get(), company));
    }

    private Session openSession(User user, Company company) {
        TokenIssuer.IssuedToken token = tokenIssuer.issue(user);
        return new Session(token.token(), token.expiresAt(), user, company);
    }

    public record Session(String token, Instant expiresAt, User user, Company company) {
    }
}
