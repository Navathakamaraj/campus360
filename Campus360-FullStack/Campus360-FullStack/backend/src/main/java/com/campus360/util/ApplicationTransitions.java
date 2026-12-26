package com.campus360.util;

import java.util.List;
import java.util.Map;

public final class ApplicationTransitions {

    public static final Map<String, List<String>> ALLOWED = Map.of(
        "DRAFT", List.of(),
        "SUBMITTED", List.of("UNDER_REVIEW", "SHORTLISTED", "REJECTED"),
        "UNDER_REVIEW", List.of("SHORTLISTED", "REJECTED"),
        "SHORTLISTED", List.of("SELECTED", "REJECTED"),
        "SELECTED", List.of(),
        "REJECTED", List.of()
    );

    public static List<String> allowedFrom(String status) {
        return ALLOWED.getOrDefault(status, List.of());
    }

    public static boolean canTransition(String from, String to) {
        return allowedFrom(from).contains(to);
    }

    private ApplicationTransitions() {}
}
