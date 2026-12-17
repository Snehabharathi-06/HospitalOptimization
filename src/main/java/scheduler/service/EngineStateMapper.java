package scheduler.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import scheduler.Appointment;
import scheduler.Doctor;
import scheduler.persistence.AppointmentEntity;
import scheduler.persistence.BookingEntity;
import scheduler.persistence.DoctorEntity;
import scheduler.persistence.UnavailablePeriod;

/**
 * Turns saved database rows into the scheduling engine's own in-memory objects.
 *
 * The engine never reads the database. Before it runs, the current state is rebuilt from the rows:
 * each Doctor gets its working hours, leave flag, unavailable periods and already confirmed bookings.
 * This class only copies data. It contains no scheduling rules and changes no row.
 *
 * Callers must pass bookings that were loaded together with their doctor and appointment
 * (BookingRepository.findAllWithDetails) and call this inside a transaction.
 */
public final class EngineStateMapper {

    private EngineStateMapper() {
    }

    /** One stored appointment request becomes one engine Appointment. */
    public static Appointment toEngineAppointment(AppointmentEntity entity) {
        return new Appointment(
                requireId(entity.getId(), "appointment"),
                entity.getPatientId(),
                entity.getSpecialization(),
                entity.getRequestedTime(),
                entity.getDurationMinutes(),
                entity.getPriority(),
                entity.getWaitingMinutes());
    }

    public static List<Appointment> toEngineAppointments(List<AppointmentEntity> entities) {
        List<Appointment> result = new ArrayList<>();
        for (AppointmentEntity entity : entities) {
            result.add(toEngineAppointment(entity));
        }
        return result;
    }

    /** A stored doctor becomes an engine Doctor with working hours, leave flag and unavailable periods (no bookings). */
    public static Doctor toEngineDoctor(DoctorEntity entity) {
        Doctor doctor = new Doctor(
                requireId(entity.getId(), "doctor"),
                entity.getName(),
                entity.getSpecialization(),
                entity.getWorkStart(),
                entity.getWorkEnd(),
                entity.isOnLeave());
        for (UnavailablePeriod period : entity.getUnavailablePeriods()) {
            doctor.markUnavailable(period.getFrom(), period.getTo());
        }
        return doctor;
    }

    /**
     * Rebuilds the full state of every doctor: as {@link #toEngineDoctor}, plus each confirmed booking
     * added to the doctor it belongs to. The result keeps the order of the doctors given.
     *
     * A booking whose doctor is missing from the list is an error, never ignored: leaving a booking
     * out would hide a taken slot from the engine and could cause a double booking.
     */
    public static List<Doctor> toEngineDoctors(List<DoctorEntity> doctors, List<BookingEntity> bookings) {
        Map<Integer, Doctor> byId = new LinkedHashMap<>();
        for (DoctorEntity entity : doctors) {
            Doctor doctor = toEngineDoctor(entity);
            byId.put(doctor.getDoctorId(), doctor);
        }

        for (BookingEntity booking : bookings) {
            int doctorId = requireId(booking.getDoctor().getId(), "booking's doctor");
            Doctor doctor = byId.get(doctorId);
            if (doctor == null) {
                throw new IllegalArgumentException("Booking " + booking.getId() + " belongs to doctor " + doctorId
                        + ", who is not in the doctor list. Stopping, because ignoring a booking could cause a double booking.");
            }
            // the three-argument version keeps the appointment on the slot, which recovery needs
            doctor.addBooking(booking.getStartTime(), booking.getEndTime(), toEngineAppointment(booking.getAppointment()));
        }
        return new ArrayList<>(byId.values());
    }

    private static int requireId(Integer id, String what) {
        if (id == null) {
            throw new IllegalArgumentException(
                    "The " + what + " has no ID yet. Only rows that are saved in the database can be given to the scheduling engine.");
        }
        return id;
    }
}