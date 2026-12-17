package scheduler.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<BookingEntity, Integer> {

    /**
     * All bookings, earliest first, with the doctor and appointment loaded in the same query.
     * Without "join fetch" each booking would trigger two extra queries when its doctor and
     * appointment are read (the "N+1" problem).
     */
    @Query("select b from BookingEntity b join fetch b.doctor join fetch b.appointment "
            + "order by b.startTime, b.id")
    List<BookingEntity> findAllWithDetails();

    /** One booking by ID, with its doctor and appointment loaded. Empty if the ID does not exist. */
    @Query("select b from BookingEntity b join fetch b.doctor join fetch b.appointment "
            + "where b.id = :id")
    Optional<BookingEntity> findByIdWithDetails(@Param("id") int id);
}