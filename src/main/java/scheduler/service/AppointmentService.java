package scheduler.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import scheduler.api.AppointmentRequest;
import scheduler.api.AppointmentResponse;
import scheduler.persistence.AppointmentEntity;
import scheduler.persistence.AppointmentRepository;

/** Stores and reads appointment requests. It expects the request to be validated already. */
@Service
public class AppointmentService {

    private final AppointmentRepository repository;

    public AppointmentService(AppointmentRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public AppointmentResponse create(AppointmentRequest request) {
        AppointmentEntity entity = new AppointmentEntity();
        copy(request, entity);
        return AppointmentResponse.from(repository.save(entity));
    }

    @Transactional(readOnly = true)
    public AppointmentResponse get(int id) {
        return AppointmentResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> list() {
        return repository.findAll().stream().map(AppointmentResponse::from).toList();
    }

    @Transactional
    public AppointmentResponse update(int id, AppointmentRequest request) {
        AppointmentEntity entity = find(id);
        copy(request, entity);
        return AppointmentResponse.from(repository.save(entity));
    }

    private AppointmentEntity find(int id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment " + id + " not found"));
    }

    private void copy(AppointmentRequest request, AppointmentEntity entity) {
        entity.setPatientId(request.patientId());
        entity.setSpecialization(request.specialization().trim());
        entity.setRequestedTime(request.requestedTime());
        entity.setDurationMinutes(request.durationMinutes());
        entity.setPriority(request.priority());
        entity.setWaitingMinutes(request.waitingMinutes() == null ? 0 : request.waitingMinutes());
    }
}
