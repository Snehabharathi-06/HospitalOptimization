package scheduler;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Starts the Spring Boot server. The scheduling engine classes in this package are not changed. */
@SpringBootApplication
public class HospitalSchedulingApplication {

    public static void main(String[] args) {
        SpringApplication.run(HospitalSchedulingApplication.class, args);
    }
}
