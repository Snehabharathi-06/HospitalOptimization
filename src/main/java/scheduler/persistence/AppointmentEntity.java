package scheduler.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import scheduler.Priority;

/**
 * Database row for an appointment REQUEST (what the patient asked for).
 * It does not hold a confirmed doctor or time: confirmed slots must pass the engine's conflict checks,
 * so they will be stored in a later step instead of being editable through a plain update.
 */
@Entity
@Table(name = "appointments")
public class AppointmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private int patientId;           // no patient table yet, so this is a plain number

    @Column(nullable = false, length = 100)
    private String specialization;

    @Column(nullable = false)
    private LocalDateTime requestedTime;

    @Column(nullable = false)
    private int durationMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority priority;

    @Column(nullable = false)
    private int waitingMinutes;

    public AppointmentEntity() {
        // required by JPA
    }

    public AppointmentEntity(int patientId, String specialization, LocalDateTime requestedTime,
                             int durationMinutes, Priority priority, int waitingMinutes) {
        this.patientId = patientId;
        this.specialization = specialization;
        this.requestedTime = requestedTime;
        this.durationMinutes = durationMinutes;
        this.priority = priority;
        this.waitingMinutes = waitingMinutes;
    }

    public Integer getId() { return id; }
    public int getPatientId() { return patientId; }
    public void setPatientId(int patientId) { this.patientId = patientId; }
    public String getSpecialization() { return specialization; }
    public void setSpecialization(String specialization) { this.specialization = specialization; }
    public LocalDateTime getRequestedTime() { return requestedTime; }
    public void setRequestedTime(LocalDateTime requestedTime) { this.requestedTime = requestedTime; }
    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public int getWaitingMinutes() { return waitingMinutes; }
    public void setWaitingMinutes(int waitingMinutes) { this.waitingMinutes = waitingMinutes; }
}
