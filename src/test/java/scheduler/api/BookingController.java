package scheduler.api;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import scheduler.service.BookingService;

/** Read confirmed bookings stored in the database. Bookings are created by the scheduling run, not here. */
@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    public BookingResponse get(@PathVariable int id) {
        return service.get(id);
    }

    @GetMapping
    public List<BookingResponse> list() {
        return service.list();
    }
}