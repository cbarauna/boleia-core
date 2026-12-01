package br.com.boleia.core.infrastructure.persistence;

import br.com.boleia.core.domain.user.Role;
import br.com.boleia.core.domain.user.User;
import br.com.boleia.core.domain.user.UserRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.quarkus.panache.common.Sort;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class PanacheUserRepository implements UserRepository {

    @Inject
    UserEntityPanacheRepo panacheRepo;

    @Override
    public void save(User user) {
        UserEntity entity = panacheRepo.findByIdOptional(user.id()).orElseGet(UserEntity::new);
        entity.id = user.id();
        entity.companyId = user.companyId();
        entity.name = user.name();
        entity.email = user.email();
        entity.passwordHash = user.passwordHash();
        entity.role = user.role().name();
        entity.createdAt = user.createdAt();
        panacheRepo.persist(entity);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return panacheRepo.find("email", User.normalizeEmail(email)).firstResultOptional().map(this::toDomain);
    }

    @Override
    public boolean existsByEmail(String email) {
        return panacheRepo.count("email", User.normalizeEmail(email)) > 0;
    }

    @Override
    public Optional<User> findById(UUID id) {
        return panacheRepo.findByIdOptional(id).map(this::toDomain);
    }

    @Override
    public List<User> findByCompany(UUID companyId) {
        return panacheRepo.find("companyId", Sort.by("name"), companyId).list().stream().map(this::toDomain).toList();
    }

    @Override
    public long countByCompany(UUID companyId) {
        return panacheRepo.count("companyId", companyId);
    }

    private User toDomain(UserEntity e) {
        return new User(e.id, e.companyId, e.name, e.email, e.passwordHash, Role.valueOf(e.role), e.createdAt);
    }
}
