package scheduler.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import scheduler.api.BookingResponse;
import scheduler.persistence.BookingRepository;

/**
 * Reads confirmed bookings. It only reads: creating bookings is not done here yet
 * (that comes with the scheduling run).
 *
 * Every method is a read-only transaction and turns the rows into BookingResponse objects before
 * returning, so the lazy doctor and appointment are read while the transaction is still open.
 */
@Service
public class BookingService {

    private final BookingRepository repository;

    public BookingService(BookingRepository repository) {
        this.repository = repository;
    }

    /** Every confirmed booking, earliest first (the order comes from the repository query). */
    @Transactional(readOnly = true)
    public List<BookingResponse> list() {
        return repository.findAllWithDetails().stream().map(BookingResponse::from).toList();
    }

    /** One booking by ID. Throws ResourceNotFoundException (HTTP 404) if there is none. */
    @Transactional(readOnly = true)
    public BookingResponse get(int id) {
        return repository.findByIdWithDetails(id)
                .map(BookingResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Booking " + id + " not found"));
    }
}