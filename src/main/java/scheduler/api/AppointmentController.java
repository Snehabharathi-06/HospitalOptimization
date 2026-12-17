package scheduler.api;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import scheduler.persistence.AppointmentRepository;
import scheduler.service.AppointmentService;
import scheduler.service.ResourceNotFoundException;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService service;

    @Autowired(required = false)
    private AppointmentRepository repository;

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

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable int id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Appointment not found: " + id);
        }
        repository.deleteById(id);
    }
}