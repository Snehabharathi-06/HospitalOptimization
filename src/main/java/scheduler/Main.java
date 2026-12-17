package scheduler;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

public class Main {
    public static void main(String[] args) {
        LocalDate day = LocalDate.of(2026, 10, 13);

        List<Doctor> doctors = List.of(
                new Doctor(1, "Dr. Rao", "Cardiology", LocalTime.of(9, 0), LocalTime.of(13, 0), false),
                new Doctor(2, "Dr. Mehta", "General", LocalTime.of(9, 0), LocalTime.of(12, 0), false),
                new Doctor(3, "Dr. Iyer", "Dermatology", LocalTime.of(9, 0), LocalTime.of(13, 0), true) // on leave
        );

        List<Appointment> requests = new ArrayList<>();
        requests.add(new Appointment(1, 101, "Cardiology", day.atTime(10, 0), 30, Priority.ROUTINE, 120));
        requests.add(new Appointment(2, 102, "Cardiology", day.atTime(10, 0), 30, Priority.EMERGENCY, 5));
        requests.add(new Appointment(3, 103, "Cardiology", day.atTime(10, 15), 30, Priority.URGENT, 60));
        requests.add(new Appointment(4, 104, "General", day.atTime(9, 0), 20, Priority.ROUTINE, 90));
        requests.add(new Appointment(5, 105, "Dermatology", day.atTime(11, 0), 30, Priority.URGENT, 45));

        SchedulingService service = new SchedulingService();

        System.out.println("=== Stage 1: priority order (who is served first) ===");
        PriorityQueue<Appointment> queue = service.buildQueue(requests);
        int position = 1;
        while (!queue.isEmpty()) {
            System.out.println(position++ + ". " + queue.poll());
        }

        System.out.println();
        System.out.println("=== Stage 2: slot assignment (who gets which doctor and time) ===");
        for (ScheduleResult result : service.schedule(requests, doctors)) {
            System.out.println(result);
        }

        runRecoveryDemo();
    }

    /** Demo: a doctor suddenly becomes unavailable and affected appointments are recovered. */
    private static void runRecoveryDemo() {
        LocalDate day = LocalDate.of(2026, 10, 13);
        Doctor rao = new Doctor(1, "Dr. Rao", "Cardiology", LocalTime.of(9, 0), LocalTime.of(13, 0), false);
        Doctor shah = new Doctor(2, "Dr. Shah", "Cardiology", LocalTime.of(11, 0), LocalTime.of(12, 0), false);
        List<Doctor> doctors = List.of(rao, shah);

        SchedulingService scheduling = new SchedulingService();
        RecoveryService recovery = new RecoveryService(scheduling);

        List<Appointment> confirmed = List.of(
                new Appointment(11, 201, "Cardiology", day.atTime(10, 0), 30, Priority.EMERGENCY, 5),
                new Appointment(12, 202, "Cardiology", day.atTime(10, 30), 30, Priority.URGENT, 60),
                new Appointment(13, 203, "Cardiology", day.atTime(11, 0), 30, Priority.ROUTINE, 120));

        System.out.println();
        System.out.println("=== Recovery demo: confirmed bookings before the problem ===");
        for (ScheduleResult r : scheduling.schedule(confirmed, doctors)) {
            System.out.println(r);
        }

        System.out.println();
        System.out.println("=== Dr. Rao becomes unavailable 10:00-12:00 (only patient of Appt#13 agrees to another doctor) ===");
        List<RecoveryCase> cases = recovery.handleDoctorUnavailable(
                rao, day.atTime(10, 0), day.atTime(12, 0), doctors, Set.of(13));
        for (RecoveryCase c : cases) {
            System.out.println(c);
        }

        System.out.println();
        System.out.println("=== Patients respond: Appt#11 accepts, Appt#12 rejects, Appt#13 accepts ===");
        recovery.acceptProposal(cases.get(0));
        recovery.rejectProposal(cases.get(1));
        recovery.acceptProposal(cases.get(2));
        for (RecoveryCase c : cases) {
            System.out.println(c);
        }
    }
}
