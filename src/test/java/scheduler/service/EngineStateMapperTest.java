package scheduler.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import scheduler.Appointment;
import scheduler.Doctor;
import scheduler.Priority;
import scheduler.RecoveryService;
import scheduler.ScheduleResult;
import scheduler.SchedulingService;
import scheduler.TimeSlot;
import scheduler.persistence.AppointmentEntity;
import scheduler.persistence.BookingEntity;
import scheduler.persistence.DoctorEntity;
import scheduler.persistence.UnavailablePeriod;

/**
 * Plain unit tests: no Spring and no database. Entity IDs are normally created by the database,
 * so the tests assign them directly with ReflectionTestUtils.
 */
class EngineStateMapperTest {

    // ---------- helpers ----------

    private static LocalDateTime at(int hour, int minute) {
        return LocalDateTime.of(2026, 10, 13, hour, minute);
    }

    private static <T> T withId(T entity, int id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    private static DoctorEntity doctorEntity(int id, String name) {
        return withId(new DoctorEntity(name, "Cardiology", LocalTime.of(9, 0), LocalTime.of(13, 0), false), id);
    }

    private static AppointmentEntity appointmentEntity(int id, int patientId, Priority priority) {
        return withId(new AppointmentEntity(patientId, "Cardiology", at(10, 0), 30, priority, 45), id);
    }

    private static BookingEntity bookingEntity(int id, AppointmentEntity appointment, DoctorEntity doctor, int hour, int minute) {
        return withId(new BookingEntity(appointment, doctor, at(hour, minute), at(hour, minute).plusMinutes(30)), id);
    }

    /** A new 30-minute Cardiology request, as the engine would receive it. */
    private static Appointment request(int id, int hour, int minute) {
        return new Appointment(id, 900 + id, "Cardiology", at(hour, minute), 30, Priority.URGENT, 0);
    }

    // ---------- appointment mapping ----------

    @Test
    void appointmentFieldsAreCopiedToTheEngineAppointment() {
        AppointmentEntity entity = withId(
                new AppointmentEntity(101, "Cardiology", at(10, 0), 30, Priority.URGENT, 45), 7);

        Appointment appointment = EngineStateMapper.toEngineAppointment(entity);

        assertEquals(7, appointment.getAppointmentId());
        assertEquals(101, appointment.getPatientId());
        assertEquals("Cardiology", appointment.getSpecialization());
        assertEquals(at(10, 0), appointment.getRequestedTime());
        assertEquals(30, appointment.getDurationMinutes());
        assertEquals(Priority.URGENT, appointment.getPriority());
        assertEquals(45, appointment.getWaitingMinutes());
    }

    @Test
    void appointmentListKeepsItsOrderAndSize() {
        List<Appointment> result = EngineStateMapper.toEngineAppointments(List.of(
                appointmentEntity(3, 301, Priority.ROUTINE),
                appointmentEntity(1, 101, Priority.EMERGENCY),
                appointmentEntity(2, 201, Priority.URGENT)));

        assertEquals(3, result.size());
        assertEquals(List.of(3, 1, 2), result.stream().map(Appointment::getAppointmentId).toList());
    }

    // ---------- doctor mapping ----------

    @Test
    void doctorFieldsAndUnavailablePeriodsAreCopied() {
        DoctorEntity entity = withId(
                new DoctorEntity("Dr. Rao", "Cardiology", LocalTime.of(9, 0), LocalTime.of(13, 0), true), 4);
        entity.getUnavailablePeriods().add(new UnavailablePeriod(at(10, 0), at(11, 0)));
        entity.getUnavailablePeriods().add(new UnavailablePeriod(at(12, 0), at(12, 30)));

        Doctor doctor = EngineStateMapper.toEngineDoctor(entity);

        assertEquals(4, doctor.getDoctorId());
        assertEquals("Dr. Rao", doctor.getName());
        assertEquals("Cardiology", doctor.getSpecialization());
        assertEquals(LocalTime.of(9, 0), doctor.getWorkStart());
        assertEquals(LocalTime.of(13, 0), doctor.getWorkEnd());
        assertTrue(doctor.isOnLeave());
        assertEquals(2, doctor.getUnavailablePeriods().size());
        assertEquals(at(10, 0), doctor.getUnavailablePeriods().get(0).getStart());
        assertEquals(at(11, 0), doctor.getUnavailablePeriods().get(0).getEnd());
        assertEquals(at(12, 0), doctor.getUnavailablePeriods().get(1).getStart());
        assertEquals(at(12, 30), doctor.getUnavailablePeriods().get(1).getEnd());
        assertTrue(doctor.getBookedSlots().isEmpty());   // this method adds no bookings
    }

    @Test
    void doctorWithoutAbsencesOrBookingsHasNone() {
        Doctor doctor = EngineStateMapper.toEngineDoctors(List.of(doctorEntity(1, "Dr. Rao")), List.of()).get(0);

        assertFalse(doctor.isOnLeave());
        assertTrue(doctor.getUnavailablePeriods().isEmpty());
        assertTrue(doctor.getBookedSlots().isEmpty());
    }

    // ---------- bookings ----------

    @Test
    void eachBookingIsAssignedToItsOwnDoctor() {
        DoctorEntity rao = doctorEntity(1, "Dr. Rao");
        DoctorEntity shah = doctorEntity(2, "Dr. Shah");

        List<Doctor> doctors = EngineStateMapper.toEngineDoctors(List.of(rao, shah), List.of(
                bookingEntity(10, appointmentEntity(11, 201, Priority.ROUTINE), rao, 10, 0),
                bookingEntity(11, appointmentEntity(12, 202, Priority.URGENT), shah, 9, 0),
                bookingEntity(12, appointmentEntity(13, 203, Priority.ROUTINE), rao, 11, 0)));

        assertEquals(2, doctors.get(0).getBookedSlots().size());   // Dr. Rao: 10:00 and 11:00
        assertEquals(1, doctors.get(1).getBookedSlots().size());   // Dr. Shah: 09:00
        assertEquals(at(10, 0), doctors.get(0).getBookedSlots().get(0).getStart());
        assertEquals(at(11, 0), doctors.get(0).getBookedSlots().get(1).getStart());
        assertEquals(at(9, 0), doctors.get(1).getBookedSlots().get(0).getStart());
    }

    @Test
    void bookedSlotKeepsItsTimesAndItsAppointment() {
        DoctorEntity rao = doctorEntity(1, "Dr. Rao");
        AppointmentEntity appointment = appointmentEntity(11, 201, Priority.EMERGENCY);

        Doctor doctor = EngineStateMapper.toEngineDoctors(
                List.of(rao), List.of(bookingEntity(10, appointment, rao, 10, 0))).get(0);

        TimeSlot slot = doctor.getBookedSlots().get(0);
        assertEquals(at(10, 0), slot.getStart());
        assertEquals(at(10, 30), slot.getEnd());
        assertEquals(11, slot.getAppointment().getAppointmentId());
        assertEquals(201, slot.getAppointment().getPatientId());
        assertEquals(Priority.EMERGENCY, slot.getAppointment().getPriority());
    }

    @Test
    void doctorOrderFollowsTheListGivenNotTheIds() {
        List<Doctor> doctors = EngineStateMapper.toEngineDoctors(
                List.of(doctorEntity(5, "Dr. Five"), doctorEntity(2, "Dr. Two"), doctorEntity(9, "Dr. Nine")), List.of());

        assertEquals(List.of(5, 2, 9), doctors.stream().map(Doctor::getDoctorId).toList());
    }

    // ---------- things that must be refused ----------

    @Test
    void bookingForADoctorMissingFromTheListIsRejectedNotIgnored() {
        DoctorEntity rao = doctorEntity(1, "Dr. Rao");
        DoctorEntity shah = doctorEntity(2, "Dr. Shah");
        BookingEntity bookingOfShah = bookingEntity(10, appointmentEntity(11, 201, Priority.ROUTINE), shah, 10, 0);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> EngineStateMapper.toEngineDoctors(List.of(rao), List.of(bookingOfShah)));

        assertTrue(error.getMessage().contains("doctor 2"), "message was: " + error.getMessage());
    }

    @Test
    void unsavedDoctorIsRejectedWithAClearMessage() {
        DoctorEntity unsaved = new DoctorEntity("Dr. New", "Cardiology", LocalTime.of(9, 0), LocalTime.of(13, 0), false);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> EngineStateMapper.toEngineDoctor(unsaved));

        assertTrue(error.getMessage().contains("no ID yet"), "message was: " + error.getMessage());
    }

    @Test
    void unsavedAppointmentIsRejectedWithAClearMessage() {
        AppointmentEntity unsaved = new AppointmentEntity(1, "Cardiology", at(10, 0), 30, Priority.ROUTINE, 0);

        assertThrows(IllegalArgumentException.class, () -> EngineStateMapper.toEngineAppointment(unsaved));
        assertThrows(IllegalArgumentException.class, () -> EngineStateMapper.toEngineAppointments(List.of(unsaved)));
    }

    @Test
    void bookingWhoseDoctorOrAppointmentIsUnsavedIsRejected() {
        DoctorEntity savedDoctor = doctorEntity(1, "Dr. Rao");
        DoctorEntity unsavedDoctor = new DoctorEntity("Dr. New", "Cardiology", LocalTime.of(9, 0), LocalTime.of(13, 0), false);
        AppointmentEntity savedAppointment = appointmentEntity(11, 201, Priority.ROUTINE);
        AppointmentEntity unsavedAppointment = new AppointmentEntity(1, "Cardiology", at(10, 0), 30, Priority.ROUTINE, 0);

        BookingEntity unsavedDoctorBooking = bookingEntity(10, savedAppointment, unsavedDoctor, 10, 0);
        BookingEntity unsavedAppointmentBooking = bookingEntity(11, unsavedAppointment, savedDoctor, 11, 0);

        assertThrows(IllegalArgumentException.class,
                () -> EngineStateMapper.toEngineDoctors(List.of(savedDoctor), List.of(unsavedDoctorBooking)));
        assertThrows(IllegalArgumentException.class,
                () -> EngineStateMapper.toEngineDoctors(List.of(savedDoctor), List.of(unsavedAppointmentBooking)));
    }

    // ---------- independence from the database rows ----------

    @Test
    void changingTheEngineDoctorLeavesTheEntityUntouched() {
        DoctorEntity entity = doctorEntity(1, "Dr. Rao");
        Doctor doctor = EngineStateMapper.toEngineDoctor(entity);

        doctor.setOnLeave(true);
        doctor.markUnavailable(at(10, 0), at(11, 0));
        doctor.addBooking(at(12, 0), at(12, 30), request(1, 12, 0));

        assertFalse(entity.isOnLeave());
        assertTrue(entity.getUnavailablePeriods().isEmpty());
    }

    // ---------- the real engine works on the rebuilt state ----------

    @Test
    void engineMovesARequestAwayFromARebuiltBooking() {
        DoctorEntity rao = doctorEntity(1, "Dr. Rao");
        List<Doctor> doctors = EngineStateMapper.toEngineDoctors(List.of(rao), List.of(
                bookingEntity(10, appointmentEntity(11, 201, Priority.ROUTINE), rao, 10, 0)));   // 10:00-10:30 taken

        ScheduleResult result = new SchedulingService().schedule(List.of(request(50, 10, 0)), doctors).get(0);

        assertTrue(result.isScheduled());
        assertEquals(at(10, 30), result.getStart());   // not 10:00
    }

    @Test
    void engineMovesARequestAwayFromARebuiltAbsence() {
        DoctorEntity rao = doctorEntity(1, "Dr. Rao");
        rao.getUnavailablePeriods().add(new UnavailablePeriod(at(11, 0), at(12, 0)));
        List<Doctor> doctors = EngineStateMapper.toEngineDoctors(List.of(rao), List.of());

        ScheduleResult result = new SchedulingService().schedule(List.of(request(50, 11, 0)), doctors).get(0);

        assertTrue(result.isScheduled());
        assertEquals(at(12, 0), result.getStart());   // not 11:00, the absence ends exactly at 12:00
    }

    @Test
    void engineStillBooksFreeTimeExactlyAsRequested() {
        DoctorEntity rao = doctorEntity(1, "Dr. Rao");
        rao.getUnavailablePeriods().add(new UnavailablePeriod(at(11, 0), at(12, 0)));
        List<Doctor> doctors = EngineStateMapper.toEngineDoctors(List.of(rao), List.of(
                bookingEntity(10, appointmentEntity(11, 201, Priority.ROUTINE), rao, 10, 0)));

        ScheduleResult result = new SchedulingService().schedule(List.of(request(50, 12, 30)), doctors).get(0);

        assertEquals(at(12, 30), result.getStart());   // nothing blocks 12:30, so nothing is moved
    }

    @Test
    void engineDoesNotBookADoctorWhoIsOnLeave() {
        DoctorEntity onLeave = withId(
                new DoctorEntity("Dr. Rao", "Cardiology", LocalTime.of(9, 0), LocalTime.of(13, 0), true), 1);
        List<Doctor> doctors = EngineStateMapper.toEngineDoctors(List.of(onLeave), List.of());

        ScheduleResult result = new SchedulingService().schedule(List.of(request(50, 10, 0)), doctors).get(0);

        assertFalse(result.isScheduled());
    }

    @Test
    void recoveryCanFindARebuiltBookingBecauseItsAppointmentIsAttached() {
        DoctorEntity rao = doctorEntity(1, "Dr. Rao");
        List<Doctor> doctors = EngineStateMapper.toEngineDoctors(List.of(rao), List.of(
                bookingEntity(10, appointmentEntity(11, 201, Priority.ROUTINE), rao, 10, 0)));   // 10:00-10:30

        List<TimeSlot> affected = new RecoveryService(new SchedulingService())
                .findAffectedBookings(doctors.get(0), at(10, 15), at(11, 0));

        assertEquals(1, affected.size());
        assertEquals(11, affected.get(0).getAppointment().getAppointmentId());
    }
}