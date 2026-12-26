package com.campus360.util;

public final class MaaIdGenerator {

    private MaaIdGenerator() {}

    public static String forApplicant(int batchStartYear, long applicantId) {
        if (batchStartYear < 2000 || batchStartYear > 2099) {
            throw new IllegalArgumentException("A valid batch start year (2000-2099) is required to create a Maa ID");
        }
        if (applicantId < 1) {
            throw new IllegalArgumentException("A valid applicant ID is required to create a Maa ID");
        }
        String yy = String.format("%02d", batchStartYear % 100);
        String paddedId = String.format("%05d", applicantId);
        return "MAA" + yy + paddedId;
    }

    public static String applicationNumber(String academicYear, long applicationId) {
        String yearPart = (academicYear != null && academicYear.length() >= 4)
            ? academicYear.substring(2, 4)
            : String.format("%02d", java.time.Year.now().getValue() % 100);
        return "MH" + yearPart + String.format("%05d", applicationId);
    }
}
