package com.campus360.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

public class DomainDtos {

    public record CreateCycleRequest(
        @NotBlank String cycle_name,
        @NotBlank String academic_year,
        @NotNull LocalDate start_date,
        @NotNull LocalDate end_date,
        String status
    ) {}

    public record UpdateCycleStatusRequest(@NotBlank String status) {}

    public record BulkStatusRequest(List<Long> ids, String to_status, String reason) {}

    public record ImportStatusRow(String application_number, String reason, Integer line) {}

    public record ImportStatusRequest(List<ImportStatusRow> rows, String to_status, String default_reason) {}

    public record DocumentReviewRequest(@NotBlank String decision, String reason) {}

    public record PresignUploadRequest(String file_name, String content_type, Long file_size) {}

    public record CreateCollegeEventRequest(@NotBlank String event_name, @NotNull LocalDate event_date, String location, String description) {}

    public record AttendanceMarkItem(String maa_id, String attendance_status) {}

    public record MarkAttendanceRequest(List<AttendanceMarkItem> marks) {}

    public record QrAttendanceRequest(@NotBlank String maa_id) {}

    public record GraduateStudentsRequest(List<Long> ids, Integer graduation_year) {}

    public record CreateVolunteerOpportunityRequest(
        String title, String description, String event_date, String location,
        Integer volunteers_needed, String eligible_department
    ) {}

    public record ReviewDecisionRequest(@NotBlank String decision, String reason) {}

    public record AddAlumniRequest(Long student_id, Integer graduation_year, String company_name, String job_title, String source) {}

    public record AddCareerRequest(
        String company_name, String job_title, String employment_type,
        String start_date, String end_date, Boolean is_current, String source
    ) {}

    public record MergeCompaniesRequest(@NotBlank String normalized_name) {}

    public record AppendEventRequest(String event_name, String occurred_at, String description) {}

    public record ReplayRequest(String consumer_name, String mode, String from_time) {}
}
