package com.assetpilot.asset_service.web;

import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ProblemDetail;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void optimisticLockConflictsFromOtherOperationsAreConflict() {
        OptimisticLockingFailureException conflict =
                new OptimisticLockingFailureException("Concurrent equipment update");

        ProblemDetail direct = handler.handleOptimisticLock(conflict);
        ProblemDetail wrapped = handler.handleUnexpected(new RuntimeException("Transaction failed", conflict));

        assertThat(direct.getStatus()).isEqualTo(409);
        assertThat(wrapped.getStatus()).isEqualTo(409);
    }
}
