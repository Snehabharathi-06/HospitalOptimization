package scheduler.api;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import scheduler.persistence.AppointmentEntity;
import scheduler.persistence.AppointmentRepository;
import scheduler.persistence.BookingEntity;
import scheduler.persistence.BookingRepository;
import scheduler.persistence.DoctorEntity;
import scheduler.persistence.DoctorRepository;
import scheduler.service.ResourceNotFoundException;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingRepository bookingRepository;
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;

    public BookingController(
            BookingRepository bookingRepository,
            DoctorRepository doctorRepository,
            AppointmentRepository appointmentRepository) {
        this.bookingRepository = bookingRepository;
        this.doctorRepository = doctorRepository;
        this.appointmentRepository = appointmentRepository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<BookingResponse> list() {
        return bookingRepository.findAllWithDetails().stream()
                .map(BookingResponse::from)
                .toList();
    }

    public record RecoverRequest(int doctorId, LocalDateTime start, LocalDateTime end) {}

    @PostMapping("/{id}/recover")
    @Transactional
    public BookingResponse recover(@PathVariable int id, @RequestBody RecoverRequest req) {
        BookingEntity existing = bookingRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + id));
        DoctorEntity newDoctor = doctorRepository.findById(req.doctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found: " + req.doctorId()));
        AppointmentEntity appt = existing.getAppointment();

        bookingRepository.delete(existing);
        bookingRepository.flush();

        BookingEntity replacement = bookingRepository.save(
                new BookingEntity(appt, newDoctor, req.start(), req.end()));
        return BookingResponse.from(replacement);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void cancel(@PathVariable int id) {
        BookingEntity existing = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + id));
        bookingRepository.delete(existing);
    }
}
