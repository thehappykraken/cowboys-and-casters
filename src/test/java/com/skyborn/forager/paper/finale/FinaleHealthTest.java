package com.skyborn.forager.paper.finale;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class FinaleHealthTest {
    @Test void configuredHealthCannotExceedTheActualServerCap() {
        assertEquals(1024.0, FinaleService.effectiveHealth(1600.0, 1024.0, 1024.0));
        assertEquals(100.0, FinaleService.effectiveHealth(100.0, 100.0, 1024.0));
        assertEquals(500.0, FinaleService.effectiveHealth(1600.0, 1024.0, 500.0));
    }
    @Test void invalidConfigurationUsesTheSafeDefault() {
        for (double value : new double[]{Double.NaN, Double.POSITIVE_INFINITY, -1, 0})
            assertEquals(1024.0, FinaleService.effectiveHealth(value, 1024.0, 1024.0));
    }
}
