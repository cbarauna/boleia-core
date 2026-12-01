package br.com.boleia.core.infrastructure.persistence;

import br.com.boleia.core.domain.shipment.Shipment;
import br.com.boleia.core.domain.shipment.ShipmentRepository;
import br.com.boleia.core.infrastructure.tenant.TenantContext;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class TenantIsolationTest {

    @Inject
    ShipmentRepository shipmentRepository;

    @Inject
    TenantContext tenantContext;

    @Test
    void empresaANaoEnxergaNemAlteraEntregasDaEmpresaB() {
        UUID companyA = UUID.randomUUID();
        UUID companyB = UUID.randomUUID();

        UUID shipmentAId = salvarEntregaNaEmpresa(companyA, "NF-A-001");
        UUID shipmentBId = salvarEntregaNaEmpresa(companyB, "NF-B-001");

        List<Shipment> listA = listarNaEmpresa(companyA);
        assertEquals(1, listA.size());
        assertEquals(shipmentAId, listA.getFirst().getId());

        Optional<Shipment> crossRead = buscarPorIdNaEmpresa(companyA, shipmentBId);
        assertTrue(crossRead.isEmpty(), "Empresa A não pode ler entrega da Empresa B");

        List<Shipment> listB = listarNaEmpresa(companyB);
        assertEquals(1, listB.size());
        assertEquals(shipmentBId, listB.getFirst().getId());
    }

    @Transactional
    UUID salvarEntregaNaEmpresa(UUID companyId, String invoiceNumber) {
        tenantContext.setCurrentTenant(companyId);
        try {
            Shipment shipment = Shipment.create(
                    companyId,
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    Instant.parse("2026-12-01T18:00:00Z"),
                    2,
                    20.0,
                    invoiceNumber,
                    "operador-teste"
            );
            shipmentRepository.save(shipment);
            return shipment.getId();
        } finally {
            tenantContext.clear();
        }
    }

    @Transactional
    List<Shipment> listarNaEmpresa(UUID companyId) {
        tenantContext.setCurrentTenant(companyId);
        try {
            return shipmentRepository.findAll();
        } finally {
            tenantContext.clear();
        }
    }

    @Transactional
    Optional<Shipment> buscarPorIdNaEmpresa(UUID companyId, UUID shipmentId) {
        tenantContext.setCurrentTenant(companyId);
        try {
            return shipmentRepository.findById(shipmentId);
        } finally {
            tenantContext.clear();
        }
    }
}
