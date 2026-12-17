package scheduler.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Whole application (controllers, services, JPA, H2 test database) driven through HTTP.
 * Each test is rolled back afterwards, so tests do not affect each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PersistenceApiIntegrationTest {

    private static final String DOCTOR = """
            {"name":"Dr. Rao","specialization":"Cardiology","workStart":"09:00","workEnd":"13:00"}""";

    private static final String APPOINTMENT = """
            {"patientId":101,"specialization":"Cardiology","requestedTime":"2026-10-13T10:00",
             "durationMinutes":30,"priority":"ROUTINE","waitingMinutes":0}""";

    @Autowired
    private MockMvc mockMvc;

    private int createAndReturnId(String url, String json) throws Exception {
        String response = mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    @Test
    void doctorCanBeCreatedReadUpdatedAndListed() throws Exception {
        int id = createAndReturnId("/api/doctors", DOCTOR);

        mockMvc.perform(get("/api/doctors/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Dr. Rao"));

        mockMvc.perform(put("/api/doctors/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(DOCTOR.replace("Dr. Rao", "Dr. Rao Kumar").replace("\"workEnd\"", "\"onLeave\":true,\"workEnd\"")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Dr. Rao Kumar"))
                .andExpect(jsonPath("$.onLeave").value(true));

        mockMvc.perform(get("/api/doctors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void appointmentCanBeCreatedReadUpdatedAndListed() throws Exception {
        int id = createAndReturnId("/api/appointments", APPOINTMENT);

        mockMvc.perform(get("/api/appointments/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("ROUTINE"));

        mockMvc.perform(put("/api/appointments/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(APPOINTMENT.replace("ROUTINE", "EMERGENCY")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("EMERGENCY"));

        mockMvc.perform(get("/api/appointments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void unknownIdsReturn404() throws Exception {
        mockMvc.perform(get("/api/doctors/9999")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/appointments/9999")).andExpect(status().isNotFound());
    }

    @Test
    void previewEndpointStillWorksAndSavesNothing() throws Exception {
        String preview = """
                {"appointments":[{"appointmentId":1,"patientId":101,"specialization":"Cardiology",
                  "requestedTime":"2026-10-13T10:00","durationMinutes":30,"priority":"URGENT"}],
                 "doctors":[{"doctorId":1,"name":"Dr. Rao","specialization":"Cardiology",
                  "workStart":"09:00","workEnd":"13:00"}]}""";

        mockMvc.perform(post("/api/scheduling/preview").contentType(MediaType.APPLICATION_JSON).content(preview))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("BOOKED"));

        mockMvc.perform(get("/api/appointments")).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/doctors")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void healthEndpointStillWorks() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
