package scheduler.api;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import scheduler.Appointment;
import scheduler.Doctor;
import scheduler.ScheduleResult;
import scheduler.SchedulingService;
import scheduler.persistence.AppointmentEntity;
import scheduler.persistence.AppointmentRepository;
import scheduler.persistence.BookingEntity;
import scheduler.persistence.BookingRepository;
import scheduler.persistence.DoctorEntity;
import scheduler.persistence.DoctorRepository;
import scheduler.service.EngineStateMapper;

@RestController
@RequestMapping("/api/scheduling")
public class SchedulingController {

    private final SchedulingService schedulingService = new SchedulingService();

    @Autowired(required = false)
    private DoctorRepository doctorRepository;

    @Autowired(required = false)
    private AppointmentRepository appointmentRepository;

    @Autowired(required = false)
    private BookingRepository bookingRepository;

    public record SchedulingRunResponse(
            boolean dryRun,
            int pending,
            int booked,
            int unscheduled,
            List<ScheduleResultResponse> bookedAppointments,
            List<ScheduleResultResponse> unscheduledAppointments) {}

    @PostMapping("/preview")
    public List<ScheduleResultResponse> preview(@RequestBody SchedulingPreviewRequest request) {
        RequestConverter.Result input = RequestConverter.convert(request);
        return schedulingService.schedule(input.appointments(), input.doctors())
                .stream()
                .map(ScheduleResultResponse::from)
                .toList();
    }

    @PostMapping("/run")
    @Transactional
    public SchedulingRunResponse run(@RequestParam(defaultValue = "false") boolean dryRun) {
        List<DoctorEntity> doctorEntities = doctorRepository.findAll();
        List<BookingEntity> existingBookings = bookingRepository.findAllWithDetails();
        Set<Integer> alreadyBookedIds = existingBookings.stream()
                .map(b -> b.getAppointment().getId())
                .collect(Collectors.toSet());

        List<AppointmentEntity> pendingEntities = appointmentRepository.findAll().stream()
                .filter(a -> !alreadyBookedIds.contains(a.getId()))
                .toList();

        List<Doctor> engineDoctors = EngineStateMapper.toEngineDoctors(doctorEntities, existingBookings);
        List<Appointment> engineAppointments = EngineStateMapper.toEngineAppointments(pendingEntities);

        List<ScheduleResult> results = schedulingService.schedule(engineAppointments, engineDoctors);

        Map<Integer, DoctorEntity> doctorById = doctorEntities.stream()
                .collect(Collectors.toMap(DoctorEntity::getId, Function.identity()));
        Map<Integer, AppointmentEntity> appointmentById = pendingEntities.stream()
                .collect(Collectors.toMap(AppointmentEntity::getId, Function.identity()));

        List<ScheduleResultResponse> bookedList = new ArrayList<>();
        List<ScheduleResultResponse> unscheduledList = new ArrayList<>();

        for (ScheduleResult r : results) {
            ScheduleResultResponse dto = ScheduleResultResponse.from(r);
            if (r.isScheduled()) {
                if (!dryRun) {
                    AppointmentEntity apptEntity = appointmentById.get(r.getAppointment().getAppointmentId());
                    DoctorEntity docEntity = doctorById.get(r.getDoctor().getDoctorId());
                    LocalDateTime start = r.getStart();
                    LocalDateTime end = start.plusMinutes(r.getAppointment().getDurationMinutes());
                    bookingRepository.save(new BookingEntity(apptEntity, docEntity, start, end));
                }
                bookedList.add(dto);
            } else {
                unscheduledList.add(dto);
            }
        }

        return new SchedulingRunResponse(
                dryRun,
                pendingEntities.size(),
                bookedList.size(),
                unscheduledList.size(),
                bookedList,
                unscheduledList);
    }
}