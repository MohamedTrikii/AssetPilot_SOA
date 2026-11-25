package com.assetpilot.asset_service.service;

import com.assetpilot.asset_service.domain.Employee;
import com.assetpilot.asset_service.dto.EmployeeDtos.EmployeeRequest;
import com.assetpilot.asset_service.repository.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.annotation.DirtiesContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verrouillage optimiste sur les employés (US-057) : une copie lue avant une autre écriture
 * ne peut plus écraser la version enregistrée.
 */
@SpringBootTest(properties = "assetpilot.seed-data=false")
@DirtiesContext
class EmployeeVersioningTest {

    @Autowired
    private EmployeeService employeeService;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Test
    void staleEmployeeCopyCannotOverwriteNewerVersion() {
        Employee created = employeeService.create(new EmployeeRequest(
                "Sarra", "Ben Ali", "sarra.versioning@assetpilot.tn", "IT", "Technicienne"));
        assertThat(created.getVersion()).isZero();

        // Copie lue par un premier utilisateur, détachée de toute transaction
        Employee staleCopy = employeeRepository.findById(created.getId()).orElseThrow();

        // Un second utilisateur modifie l'employé entre-temps
        employeeService.update(created.getId(), new EmployeeRequest(
                "Sarra", "Ben Ali", "sarra.versioning@assetpilot.tn", "Support", "Responsable"));
        assertThat(employeeRepository.findById(created.getId()).orElseThrow().getVersion()).isEqualTo(1L);

        // Le premier enregistre sa copie obsolète : refusé au lieu d'écraser la modification
        staleCopy.setDepartment("Finance");
        assertThatThrownBy(() -> employeeRepository.saveAndFlush(staleCopy))
                .isInstanceOf(OptimisticLockingFailureException.class);

        Employee persisted = employeeRepository.findById(created.getId()).orElseThrow();
        assertThat(persisted.getDepartment()).isEqualTo("Support");
        assertThat(persisted.getVersion()).isEqualTo(1L);
    }
}
