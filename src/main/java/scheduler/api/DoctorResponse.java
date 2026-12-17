package scheduler.api;

import java.util.List;
import scheduler.persistence.DoctorEntity;

/** JSON view of a stored doctor. Times are plain text such as "09:00" and "2026-10-13T10:00". */
public record DoctorResponse(int id, String name, String specialization, String workStart, String workEnd,
                             boolean onLeave, List<PeriodResponse> unavailablePeriods) {

    public record PeriodResponse(String from, String to) {
    }

    public static DoctorResponse from(DoctorEntity e) {
        return new DoctorResponse(
                e.getId(), e.getName(), e.getSpecialization(),
                e.getWorkStart().toString(), e.getWorkEnd().toString(), e.isOnLeave(),
                e.getUnavailablePeriods().stream()
                        .map(p -> new PeriodResponse(p.getFrom().toString(), p.getTo().toString()))
                        .toList());
    }
}
