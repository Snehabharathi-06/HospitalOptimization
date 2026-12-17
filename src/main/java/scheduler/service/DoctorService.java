package scheduler.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import scheduler.api.DoctorRequest;
import scheduler.api.DoctorResponse;
import scheduler.persistence.DoctorEntity;
import scheduler.persistence.DoctorRepository;
import scheduler.persistence.UnavailablePeriod;

/** Stores and reads doctors. It expects the request to be validated already (the controller does that). */
@Service
public class DoctorService {

    private final DoctorRepository repository;

    public DoctorService(DoctorRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public DoctorResponse create(DoctorRequest request) {
        DoctorEntity entity = new DoctorEntity();
        copy(request, entity);
        return DoctorResponse.from(repository.save(entity));
    }

    @Transactional(readOnly = true)
    public DoctorResponse get(int id) {
        return DoctorResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public List<DoctorResponse> list() {
        return repository.findAll().stream().map(DoctorResponse::from).toList();
    }

    @Transactional
    public DoctorResponse update(int id, DoctorRequest request) {
        DoctorEntity entity = find(id);
        copy(request, entity);
        return DoctorResponse.from(repository.save(entity));
    }

    private DoctorEntity find(int id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor " + id + " not found"));
    }

    private void copy(DoctorRequest request, DoctorEntity entity) {
        entity.setName(request.name().trim());
        entity.setSpecialization(request.specialization().trim());
        entity.setWorkStart(request.workStart());
        entity.setWorkEnd(request.workEnd());
        entity.setOnLeave(Boolean.TRUE.equals(request.onLeave()));

        entity.getUnavailablePeriods().clear();
        if (request.unavailablePeriods() != null) {
            for (DoctorRequest.PeriodRequest p : request.unavailablePeriods()) {
                entity.getUnavailablePeriods().add(new UnavailablePeriod(p.from(), p.to()));
            }
        }
    }
}
