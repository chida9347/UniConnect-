package com.uniconnect;

import com.uniconnect.security.RequestBudget;
import org.junit.jupiter.api.Test;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

class RequestBudgetTest {
    @Test void limitsAndExpiresWithoutUnboundedKeys() {
        AtomicLong millis = new AtomicLong(1000);
        Clock clock = new Clock() {
            public ZoneId getZone() { return ZoneOffset.UTC; }
            public Clock withZone(ZoneId zone) { return this; }
            public Instant instant() { return Instant.ofEpochMilli(millis.get()); }
        };
        RequestBudget budget = new RequestBudget(clock, 2);
        assertEquals(0, budget.acquire("a", 2, 60000));
        assertEquals(0, budget.acquire("a", 2, 60000));
        assertEquals(60, budget.acquire("a", 2, 60000));
        assertEquals(0, budget.acquire("b", 2, 60000));
        assertTrue(budget.acquire("c", 2, 60000) > 0);
        millis.addAndGet(60000);
        assertEquals(0, budget.acquire("c", 2, 60000));
    }
}
