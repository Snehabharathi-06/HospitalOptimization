package scheduler.api;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import scheduler.Appointment;
import scheduler.Doctor;
import scheduler.Priority;

/**
 * Checks a SchedulingPreviewRequest and turns it into the engine's own Appointment and Doctor objects.
 * It only validates and converts; all scheduling is done by SchedulingService.
 * Every problem found is collected, so the caller sees all mistakes at once.
 */
final class RequestConverter {

    record Result(List<Appointment> appointments, List<Doctor> doctors) {
    }

    private RequestConverter() {
    }

    static Result convert(SchedulingPreviewRequest request) {
        List<String> errors = new ArrayList<>();
        List<Appointment> appointments = new ArrayList<>();
        List<Doctor> doctors = new ArrayList<>();

        if (request.appointments() == null || request.appointments().isEmpty()) {
            errors.add("appointments: at least one appointment is required");
        } else {
            for (int i = 0; i < request.appointments().size(); i++) {
                Appointment a = toAppointment(request.appointments().get(i), "appointments[" + i + "]", errors);
                if (a != null) appointments.add(a);
            }
        }

        if (request.doctors() == null || request.doctors().isEmpty()) {
            errors.add("doctors: at least one doctor is required");
        } else {
            for (int i = 0; i < request.doctors().size(); i++) {
                Doctor d = toDoctor(request.doctors().get(i), "doctors[" + i + "]", errors);
                if (d != null) doctors.add(d);
            }
        }

        if (!errors.isEmpty()) {
            throw new InvalidRequestException(errors);
        }
        return new Result(appointments, doctors);
    }

    private static Appointment toAppointment(SchedulingPreviewRequest.AppointmentDto dto, String path, List<String> errors) {
        if (dto == null) {
            errors.add(path + ": must not be null");
            return null;
        }
        int before = errors.size();

        boolean idOk = required(dto.appointmentId(), path + ".appointmentId", errors);
        boolean patientOk = required(dto.patientId(), path + ".patientId", errors);
        boolean specOk = notBlank(dto.specialization(), path + ".specialization", errors);
        LocalDateTime requested = parseDateTime(dto.requestedTime(), path + ".requestedTime", errors);
        Priority priority = parsePriority(dto.priority(), path + ".priority", errors);

        boolean durationOk = required(dto.durationMinutes(), path + ".durationMinutes", errors);
        if (durationOk && dto.durationMinutes() <= 0) {
            errors.add(path + ".durationMinutes: must be greater than 0");
            durationOk = false;
        }
        int waiting = 0;
        if (dto.waitingMinutes() != null) {
            if (dto.waitingMinutes() < 0) {
                errors.add(path + ".waitingMinutes: must not be negative");
            } else {
                waiting = dto.waitingMinutes();
            }
        }

        if (errors.size() > before || !idOk || !patientOk || !specOk || !durationOk) {
            return null;
        }
        return new Appointment(dto.appointmentId(), dto.patientId(), dto.specialization().trim(),
                requested, dto.durationMinutes(), priority, waiting);
    }

    private static Doctor toDoctor(SchedulingPreviewRequest.DoctorDto dto, String path, List<String> errors) {
        if (dto == null) {
            errors.add(path + ": must not be null");
            return null;
        }
        int before = errors.size();

        required(dto.doctorId(), path + ".doctorId", errors);
        notBlank(dto.name(), path + ".name", errors);
        notBlank(dto.specialization(), path + ".specialization", errors);
        LocalTime start = parseTime(dto.workStart(), path + ".workStart", errors);
        LocalTime end = parseTime(dto.workEnd(), path + ".workEnd", errors);
        if (start != null && end != null && !start.isBefore(end)) {
            errors.add(path + ": workStart must be before workEnd");
        }

        List<LocalDateTime[]> periods = new ArrayList<>();
        if (dto.unavailablePeriods() != null) {
            for (int i = 0; i < dto.unavailablePeriods().size(); i++) {
                SchedulingPreviewRequest.PeriodDto p = dto.unavailablePeriods().get(i);
                String pp = path + ".unavailablePeriods[" + i + "]";
                if (p == null) {
                    errors.add(pp + ": must not be null");
                    continue;
                }
                LocalDateTime from = parseDateTime(p.from(), pp + ".from", errors);
                LocalDateTime to = parseDateTime(p.to(), pp + ".to", errors);
                if (from != null && to != null) {
                    if (from.isBefore(to)) {
                        periods.add(new LocalDateTime[]{from, to});
                    } else {
                        errors.add(pp + ": from must be before to");
                    }
                }
            }
        }

        if (errors.size() > before) {
            return null;
        }
        Doctor doctor = new Doctor(dto.doctorId(), dto.name().trim(), dto.specialization().trim(),
                start, end, Boolean.TRUE.equals(dto.onLeave()));
        for (LocalDateTime[] p : periods) {
            doctor.markUnavailable(p[0], p[1]);
        }
        return doctor;
    }

    // ---------- small field checks ----------

    private static boolean required(Object value, String field, List<String> errors) {
        if (value == null) {
            errors.add(field + ": is required");
            return false;
        }
        return true;
    }

    private static boolean notBlank(String value, String field, List<String> errors) {
        if (value == null || value.isBlank()) {
            errors.add(field + ": is required and must not be blank");
            return false;
        }
        return true;
    }

    private static LocalDateTime parseDateTime(String value, String field, List<String> errors) {
        if (value == null || value.isBlank()) {
            errors.add(field + ": is required");
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim());
        } catch (DateTimeParseException e) {
            errors.add(field + ": '" + value + "' is not a valid date-time, expected e.g. 2026-10-13T10:00");
            return null;
        }
    }

    private static LocalTime parseTime(String value, String field, List<String> errors) {
        if (value == null || value.isBlank()) {
            errors.add(field + ": is required");
            return null;
        }
        try {
            return LocalTime.parse(value.trim());
        } catch (DateTimeParseException e) {
            errors.add(field + ": '" + value + "' is not a valid time, expected e.g. 09:00");
            return null;
        }
    }

    private static Priority parsePriority(String value, String field, List<String> errors) {
        if (value == null || value.isBlank()) {
            errors.add(field + ": is required");
            return null;
        }
        try {
            return Priority.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            errors.add(field + ": '" + value + "' is not valid, expected one of " + Arrays.toString(Priority.values()));
            return null;
        }
    }
}
