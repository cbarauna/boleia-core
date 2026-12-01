package br.com.boleia.core.application.user;

import br.com.boleia.core.application.auth.EmailAlreadyRegisteredException;
import br.com.boleia.core.application.auth.InvalidPasswordException;
import br.com.boleia.core.application.auth.PasswordHasher;
import br.com.boleia.core.application.auth.PasswordPolicy;
import br.com.boleia.core.application.shared.PlanLimitException;
import br.com.boleia.core.application.shared.ResourceNotFoundException;
import br.com.boleia.core.domain.company.Company;
import br.com.boleia.core.domain.company.CompanyRepository;
import br.com.boleia.core.domain.company.PlanLimits;
import br.com.boleia.core.domain.user.Role;
import br.com.boleia.core.domain.user.User;
import br.com.boleia.core.domain.user.UserRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Equipe do escritório. users não passa pelo discriminador do Hibernate (ADR-014):
 * todo método aqui recebe o companyId do token e filtra por ele.
 */
@ApplicationScoped
public class UserService {

    @Inject
    UserRepository userRepository;

    @Inject
    CompanyRepository companyRepository;

    @Inject
    PasswordHasher passwordHasher;

    /**
     * Cria um usuário com senha inicial, que o dono repassa e a pessoa troca depois.
     * O convite por e-mail vem com o notification-worker.
     */
    @Transactional
    public User create(UUID companyId, String name, String email, String initialPassword, Role role) {
        PasswordPolicy.validate(initialPassword);
        // A trava na empresa faz duas criações simultâneas contarem uma depois da outra,
        // sem furar o limite do plano.
        Company company = companyRepository.findByIdForUpdate(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Empresa não encontrada"));
        int limit = PlanLimits.maxOfficeUsers(company.plan());
        if (userRepository.countByCompany(companyId) >= limit) {
            throw new PlanLimitException("O plano " + company.plan().displayName()
                    + " permite até " + limit + " usuários no escritório");
        }
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }
        User user = User.create(companyId, name, email, passwordHasher.hash(initialPassword), role, Instant.now());
        userRepository.save(user);
        return user;
    }

    @Transactional
    public List<User> listTeam(UUID companyId) {
        return userRepository.findByCompany(companyId);
    }

    /** Troca a própria senha. Tokens já emitidos continuam válidos até expirar (ADR-014). */
    @Transactional
    public void changePassword(UUID userId, String currentPassword, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
        if (!passwordHasher.verify(currentPassword, user.passwordHash())) {
            throw new InvalidPasswordException("Senha atual não confere");
        }
        PasswordPolicy.validate(newPassword);
        userRepository.save(user.withPasswordHash(passwordHasher.hash(newPassword)));
    }
}
