package com.acko.claims.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * B1. Documents required by claim type (official ops playbook).
 * Also used in Level 2 by triage rule R3 (DOCS_PENDING).
 */
public final class RequiredDocuments {

    private static final Map<String, List<String>> REQUIRED = new LinkedHashMap<>();

    static {
        REQUIRED.put("accident", List.of("RC", "DRIVING_LICENCE", "REPAIR_ESTIMATE", "PHOTOS"));
        REQUIRED.put("theft", List.of("RC", "DRIVING_LICENCE", "FIR", "BOTH_KEYS"));
        REQUIRED.put("flood", List.of("RC", "PHOTOS", "REPAIR_ESTIMATE"));
        REQUIRED.put("glass", List.of("RC", "PHOTOS", "REPAIR_ESTIMATE"));
    }

    private RequiredDocuments() {
    }

    public static List<String> supportedTypes() {
        return List.copyOf(REQUIRED.keySet());
    }

    public static boolean isSupported(String claimType) {
        return claimType != null && REQUIRED.containsKey(claimType.trim().toLowerCase());
    }

    public static List<String> forType(String claimType) {
        if (!isSupported(claimType)) {
            return List.of();
        }
        return REQUIRED.get(claimType.trim().toLowerCase());
    }

    /**
     * Documents from the official checklist that have not been submitted yet (checklist order preserved).
     */
    public static List<String> missing(String claimType, List<String> submitted) {
        List<String> normalized = submitted == null ? List.of()
                : submitted.stream()
                        .filter(s -> s != null && !s.isBlank())
                        .map(s -> s.trim().toUpperCase())
                        .toList();
        List<String> missing = new ArrayList<>();
        for (String required : forType(claimType)) {
            if (!normalized.contains(required)) {
                missing.add(required);
            }
        }
        return missing;
    }
}
