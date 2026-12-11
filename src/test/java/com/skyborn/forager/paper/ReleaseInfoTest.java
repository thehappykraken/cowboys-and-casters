package com.skyborn.forager.paper;

import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReleaseInfoTest {
    @Test
    void shippedReleaseJsonParses() throws Exception {
        try (Reader reader = new InputStreamReader(getClass().getResourceAsStream("/release.json"), StandardCharsets.UTF_8)) {
            ReleaseInfo info = ReleaseInfo.parse(reader);
            assertTrue(info.release().matches("^\\d+\\.\\d+\\.\\d+-alpha\\.\\d+$"), info.release());
            assertTrue(info.stateSchema() > 0);
            assertTrue(info.clothingRevision() > 0);
        }
    }

    @Test
    void missingFieldsAreRejected() {
        var error = assertThrows(IllegalArgumentException.class, () -> ReleaseInfo.parse(new StringReader("{\"release\":\"x\"}")));
        assertEquals("release.json is missing state_schema", error.getMessage());
    }
}
