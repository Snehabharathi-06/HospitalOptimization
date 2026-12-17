package scheduler.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Database row for a doctor. The scheduling engine's own Doctor class is not touched. */
@Entity
@Table(name = "doctors")
public class DoctorEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 100)
    private String specialization;

    @Column(nullable = false)
    private LocalTime workStart;

    @Column(nullable = false)
    private LocalTime workEnd;

    @Column(nullable = false)
    private boolean onLeave;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "doctor_unavailable_periods", joinColumns = @JoinColumn(name = "doctor_id"))
    private List<UnavailablePeriod> unavailablePeriods = new ArrayList<>();

    public DoctorEntity() {
        // required by JPA
    }

    public DoctorEntity(String name, String specialization, LocalTime workStart, LocalTime workEnd, boolean onLeave) {
        this.name = name;
        this.specialization = specialization;
        this.workStart = workStart;
        this.workEnd = workEnd;
        this.onLeave = onLeave;
    }

    public Integer getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSpecialization() { return specialization; }
    public void setSpecialization(String specialization) { this.specialization = specialization; }
    public LocalTime getWorkStart() { return workStart; }
    public void setWorkStart(LocalTime workStart) { this.workStart = workStart; }
    public LocalTime getWorkEnd() { return workEnd; }
    public void setWorkEnd(LocalTime workEnd) { this.workEnd = workEnd; }
    public boolean isOnLeave() { return onLeave; }
    public void setOnLeave(boolean onLeave) { this.onLeave = onLeave; }
    public List<UnavailablePeriod> getUnavailablePeriods() { return unavailablePeriods; }
}
