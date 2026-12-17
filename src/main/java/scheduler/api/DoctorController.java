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
import scheduler.service.DoctorService;

/** Create, read, update and list doctors stored in the database. */
@RestController
@RequestMapping("/api/doctors")
public class DoctorController {

    private final DoctorService service;

    public DoctorController(DoctorService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DoctorResponse create(@RequestBody DoctorRequest request) {
        request.validateOrThrow();
        return service.create(request);
    }

    @GetMapping("/{id}")
    public DoctorResponse get(@PathVariable int id) {
        return service.get(id);
    }

    @GetMapping
    public List<DoctorResponse> list() {
        return service.list();
    }

    @PutMapping("/{id}")
    public DoctorResponse update(@PathVariable int id, @RequestBody DoctorRequest request) {
        request.validateOrThrow();
        return service.update(id, request);
    }
}
