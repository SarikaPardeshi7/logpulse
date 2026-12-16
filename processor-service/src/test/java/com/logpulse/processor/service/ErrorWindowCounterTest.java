package com.logpulse.processor.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ErrorWindowCounterTest {

    private MutableClock clock;
    private ErrorWindowCounter counter;

    @BeforeEach
    void setUp() {
        clock = new MutableClock();
        counter = new ErrorWindowCounter(clock);
    }

    @Test
    void countsOnlyErrorsInsideTheWindow() {
        counter.recordError("payment-service");
        counter.recordError("payment-service");
        counter.recordError("payment-service");

        clock.advanceSeconds(90);
        counter.recordError("payment-service");
        counter.recordError("payment-service");

        assertThat(counter.countErrors("payment-service", 60)).isEqualTo(2);
        assertThat(counter.countErrors("payment-service", 600)).isEqualTo(5);
    }

    @Test
    void forgetsErrorsOlderThanTenMinutes() {
        counter.recordError("payment-service");

        clock.advanceSeconds(11 * 60);
        counter.recordError("payment-service");

        assertThat(counter.countErrors("payment-service", 600)).isEqualTo(1);
    }

    @Test
    void unknownServiceHasZeroErrors() {
        assertThat(counter.countErrors("nobody", 60)).isZero();
    }

    @Test
    void registeredServiceShowsZeroUntilAnErrorArrives() {
        counter.registerService("order-service");

        assertThat(counter.countAll(60)).containsEntry("order-service", 0);
    }

    @Test
    void countAllReportsEachServiceSeparately() {
        counter.recordError("payment-service");
        counter.recordError("payment-service");
        counter.recordError("order-service");

        assertThat(counter.countAll(60))
                .containsEntry("payment-service", 2)
                .containsEntry("order-service", 1);
    }
}