package scheduler.api;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import scheduler.service.AppointmentService;

/** Create, read, update and list appointment REQUESTS stored in the database (no slot is confirmed here). */
@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService service;

    public AppointmentController(AppointmentService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse create(@RequestBody AppointmentRequest request) {
        request.validateOrThrow();
        return service.create(request);
    }

    @GetMapping("/{id}")
    public AppointmentResponse get(@PathVariable int id) {
        return service.get(id);
    }

    @GetMapping
    public List<AppointmentResponse> list() {
        return service.list();
    }

    @PutMapping("/{id}")
    public AppointmentResponse update(@PathVariable int id, @RequestBody AppointmentRequest request) {
        request.validateOrThrow();
        return service.update(id, request);
    }
}
