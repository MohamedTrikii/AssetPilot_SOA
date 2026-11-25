package com.assetpilot.asset_service.service;

import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.domain.EquipmentType;
import com.assetpilot.asset_service.dto.EquipmentDtos.EquipmentRequest;
import com.assetpilot.asset_service.repository.EquipmentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "assetpilot.seed-data=false")
@DirtiesContext
class EquipmentConcurrencyTest {

    @Autowired
    private EquipmentService equipmentService;

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void concurrentUpdatesDoNotOverwriteEachOther() throws Exception {
        Equipment created = equipmentService.create(new EquipmentRequest(
                "T-CONCURRENT", "Initial", EquipmentType.LAPTOP, "Test", "Model",
                "SN-CONCURRENT", null, null));
        CountDownLatch bothLoaded = new CountDownLatch(2);
        CountDownLatch allowFlush = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);

        try {
            Future<Throwable> first = executor.submit(() -> updateInTransaction(
                    transactions, created.getId(), "First writer", bothLoaded, allowFlush));
            Future<Throwable> second = executor.submit(() -> updateInTransaction(
                    transactions, created.getId(), "Second writer", bothLoaded, allowFlush));

            assertThat(bothLoaded.await(10, TimeUnit.SECONDS)).isTrue();
            allowFlush.countDown();

            Throwable firstFailure = first.get(15, TimeUnit.SECONDS);
            Throwable secondFailure = second.get(15, TimeUnit.SECONDS);
            AtomicInteger successes = new AtomicInteger();
            if (firstFailure == null) {
                successes.incrementAndGet();
            }
            if (secondFailure == null) {
                successes.incrementAndGet();
            }
            Throwable failedUpdate = firstFailure != null ? firstFailure : secondFailure;

            assertThat(successes).hasValue(1);
            assertThat(hasOptimisticLockCause(failedUpdate)).isTrue();

            Equipment persisted = equipmentRepository.findById(created.getId()).orElseThrow();
            assertThat(persisted.getName()).isIn("First writer", "Second writer");
            assertThat(persisted.getVersion()).isEqualTo(1L);
        } finally {
            allowFlush.countDown();
            executor.shutdownNow();
        }
    }

    private Throwable updateInTransaction(TransactionTemplate transactions, Long id, String name,
                                           CountDownLatch bothLoaded, CountDownLatch allowFlush) {
        try {
            transactions.executeWithoutResult(status -> {
                Equipment equipment = equipmentRepository.findById(id).orElseThrow();
                equipment.setName(name);
                bothLoaded.countDown();
                await(allowFlush);
                equipmentRepository.flush();
            });
            return null;
        } catch (RuntimeException exception) {
            return exception;
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for concurrent writer");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Concurrent writer interrupted", exception);
        }
    }

    private static boolean hasOptimisticLockCause(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof OptimisticLockingFailureException
                    || cause instanceof jakarta.persistence.OptimisticLockException
                    || cause instanceof ObjectOptimisticLockingFailureException) {
                return true;
            }
        }
        return false;
    }
}
