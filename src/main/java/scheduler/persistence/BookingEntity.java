package scheduler.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

/**
 * A CONFIRMED appointment slot: this appointment will be seen by this doctor at this time.
 * The table holds only live bookings. If a booking is cancelled (for example because the doctor
 * becomes unavailable) its row is removed, and the original details are kept in the recovery case.
 *
 * A booking never changes after it is created, so there are no setters.
 */
@Entity
@Table(name = "bookings",
        // one live booking per appointment: the database itself refuses a second one
        uniqueConstraints = @UniqueConstraint(name = "uk_bookings_appointment", columnNames = "appointment_id"),
        // speeds up "what does this doctor have on this day?" lookups
        indexes = @Index(name = "idx_bookings_doctor_start", columnList = "doctor_id, start_time"))
public class BookingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false)
    private AppointmentEntity appointment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private DoctorEntity doctor;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    protected BookingEntity() {
        // required by JPA
    }

    public BookingEntity(AppointmentEntity appointment, DoctorEntity doctor,
                         LocalDateTime startTime, LocalDateTime endTime) {
        this.appointment = appointment;
        this.doctor = doctor;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public Integer getId() { return id; }
    public AppointmentEntity getAppointment() { return appointment; }
    public DoctorEntity getDoctor() { return doctor; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
}