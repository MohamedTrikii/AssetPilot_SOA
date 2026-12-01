package com.assetpilot.asset_service.repository;

import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.domain.EquipmentStatus;
import com.assetpilot.asset_service.domain.EquipmentType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers(disabledWithoutDocker = true)
@DataJpaTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate"
})
class PostgreSqlPersistenceTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("assetpilot_test")
            .withUsername("assetpilot")
            .withPassword("assetpilot");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Test
    void persistsAndRetrievesEquipmentThroughPostgreSql() {
        Equipment equipment = new Equipment();
        equipment.setAssetTag("AST-PG-001");
        equipment.setName("Laptop PostgreSQL");
        equipment.setType(EquipmentType.LAPTOP);
        equipment.setBrand("Dell");
        equipment.setModel("Latitude");
        equipment.setSerialNumber("SN-PG-001");
        equipment.setStatus(EquipmentStatus.AVAILABLE);

        Equipment saved = equipmentRepository.saveAndFlush(equipment);

        assertThat(saved.getId()).isNotNull();
        assertThat(equipmentRepository.findByAssetTag("AST-PG-001"))
                .isPresent()
                .get()
                .extracting(Equipment::getSerialNumber)
                .isEqualTo("SN-PG-001");
    }

    @Test
    void databaseEnforcesUniqueAssetTag() {
        Equipment first = equipment("AST-PG-DUP", "SN-PG-DUP-1");
        equipmentRepository.saveAndFlush(first);

        Equipment duplicate = equipment("AST-PG-DUP", "SN-PG-DUP-2");

        assertThatThrownBy(() -> equipmentRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Equipment equipment(String assetTag, String serialNumber) {
        Equipment equipment = new Equipment();
        equipment.setAssetTag(assetTag);
        equipment.setName("Equipment " + assetTag);
        equipment.setType(EquipmentType.OTHER);
        equipment.setSerialNumber(serialNumber);
        equipment.setStatus(EquipmentStatus.AVAILABLE);
        return equipment;
    }
}
