package scheduler.api;

import java.util.List;

/**
 * JSON body of POST /api/scheduling/preview.
 * Dates, times and priority are plain Strings on purpose, so RequestConverter can check them
 * and report every mistake in one clear 400 response.
 */
public record SchedulingPreviewRequest(List<AppointmentDto> appointments, List<DoctorDto> doctors) {

    public record AppointmentDto(Integer appointmentId, Integer patientId, String specialization,
                                 String requestedTime,      // e.g. "2026-10-13T10:00"
                                 Integer durationMinutes,
                                 String priority,           // EMERGENCY, URGENT or ROUTINE
                                 Integer waitingMinutes) {  // optional, defaults to 0
    }

    public record DoctorDto(Integer doctorId, String name, String specialization,
                            String workStart,               // e.g. "09:00"
                            String workEnd,                 // e.g. "13:00"
                            Boolean onLeave,                // optional, defaults to false
                            List<PeriodDto> unavailablePeriods) {  // optional
    }

    public record PeriodDto(String from, String to) {       // e.g. "2026-10-13T10:00"
    }
}
