package scheduler.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDateTime;

/** A time range in which a doctor cannot see patients. Stored in its own table, linked to the doctor. */
@Embeddable
public class UnavailablePeriod {

    @Column(name = "period_from", nullable = false)   // "from" is a reserved word in SQL
    private LocalDateTime from;

    @Column(name = "period_to", nullable = false)
    private LocalDateTime to;

    protected UnavailablePeriod() {
        // required by JPA
    }

    public UnavailablePeriod(LocalDateTime from, LocalDateTime to) {
        this.from = from;
        this.to = to;
    }

    public LocalDateTime getFrom() { return from; }
    public LocalDateTime getTo() { return to; }
}
