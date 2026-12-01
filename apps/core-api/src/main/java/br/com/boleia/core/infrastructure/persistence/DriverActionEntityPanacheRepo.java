package br.com.boleia.core.infrastructure.persistence;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.UUID;

@ApplicationScoped
public class DriverActionEntityPanacheRepo implements PanacheRepositoryBase<DriverActionEntity, UUID> {
}
