package com.acko.claims.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class RequiredDocumentsTest {

    @Test
    void accidentWithMissingEstimate() {
        var missing = RequiredDocuments.missing("accident",
                List.of("RC", "DRIVING_LICENCE", "PHOTOS"));
        assertEquals(List.of("REPAIR_ESTIMATE"), missing);
    }

    @Test
    void theftComplete() {
        var missing = RequiredDocuments.missing("theft",
                List.of("RC", "DRIVING_LICENCE", "FIR", "BOTH_KEYS"));
        assertTrue(missing.isEmpty());
    }

    @Test
    void glassChecklistOrder() {
        assertEquals(List.of("RC", "PHOTOS", "REPAIR_ESTIMATE"), RequiredDocuments.forType("glass"));
    }

    @Test
    void caseInsensitiveAndNullSafe() {
        assertEquals(List.of("RC", "DRIVING_LICENCE", "FIR", "BOTH_KEYS"),
                RequiredDocuments.forType("Theft"));
        assertTrue(RequiredDocuments.missing("accident", null)
                .containsAll(List.of("RC", "DRIVING_LICENCE", "REPAIR_ESTIMATE", "PHOTOS")));
        assertTrue(RequiredDocuments.missing("unknown", List.of("RC")).isEmpty());
    }

    @Test
    void supportedTypes() {
        assertEquals(List.of("accident", "theft", "flood", "glass"),
                RequiredDocuments.supportedTypes());
    }
}
