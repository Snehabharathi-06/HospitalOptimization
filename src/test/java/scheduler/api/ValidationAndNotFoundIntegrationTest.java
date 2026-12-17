package scheduler.api;

import static org.hamcrest.Matchers.hasItem;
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
 * Whole application over HTTP with the H2 test database: rejected requests must be refused
 * with the right status AND must leave the stored data exactly as it was.
 * (Each test is rolled back afterwards. Because a test shares one transaction, the proof that data
 * really reaches the database is in the service and repository tests, which flush and clear the cache.)
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ValidationAndNotFoundIntegrationTest {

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

    private void assertNothingStored() throws Exception {
        mockMvc.perform(get("/api/doctors")).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/appointments")).andExpect(jsonPath("$.length()").value(0));
    }

    // ---------- rejected creates store nothing ----------

    @Test
    void invalidDoctor_isRefusedAndNothingIsStored() throws Exception {
        String invalid = DOCTOR.replace("\"Dr. Rao\"", "\" \"").replace("\"13:00\"", "\"08:00\"");

        mockMvc.perform(post("/api/doctors").contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        assertNothingStored();
    }

    @Test
    void invalidAppointment_isRefusedAndNothingIsStored() throws Exception {
        String invalid = APPOINTMENT.replace("\"durationMinutes\":30", "\"durationMinutes\":0");

        mockMvc.perform(post("/api/appointments").contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages", hasItem("durationMinutes: must be greater than 0")));

        assertNothingStored();
    }

    @Test
    void unknownPriorityName_isRefusedAndNothingIsStored() throws Exception {
        mockMvc.perform(post("/api/appointments").contentType(MediaType.APPLICATION_JSON)
                        .content(APPOINTMENT.replace("ROUTINE", "SUPER_URGENT")))
                .andExpect(status().isBadRequest());

        assertNothingStored();
    }

    @Test
    void malformedJson_isRefusedAndNothingIsStored() throws Exception {
        mockMvc.perform(post("/api/doctors").contentType(MediaType.APPLICATION_JSON).content("{ not json"))
                .andExpect(status().isBadRequest());

        assertNothingStored();
    }

    // ---------- not found ----------

    @Test
    void updatingAnUnknownDoctor_returns404AndCreatesNothing() throws Exception {
        mockMvc.perform(put("/api/doctors/9999").contentType(MediaType.APPLICATION_JSON).content(DOCTOR))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.messages[0]").value("Doctor 9999 not found"));

        assertNothingStored();
    }

    @Test
    void updatingAnUnknownAppointment_returns404AndCreatesNothing() throws Exception {
        mockMvc.perform(put("/api/appointments/9999").contentType(MediaType.APPLICATION_JSON).content(APPOINTMENT))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.messages[0]").value("Appointment 9999 not found"));

        assertNothingStored();
    }

    @Test
    void nonNumericIds_return400() throws Exception {
        mockMvc.perform(get("/api/doctors/abc")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/appointments/abc")).andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/doctors/abc").contentType(MediaType.APPLICATION_JSON).content(DOCTOR))
                .andExpect(status().isBadRequest());
    }

    // ---------- rejected updates leave stored data unchanged ----------

    @Test
    void invalidDoctorUpdate_isRefusedAndStoredDoctorIsUnchanged() throws Exception {
        int id = createAndReturnId("/api/doctors", DOCTOR);
        String invalid = DOCTOR.replace("Dr. Rao", "Dr. Changed").replace("\"13:00\"", "\"08:00\"");

        mockMvc.perform(put("/api/doctors/" + id).contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/doctors/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Dr. Rao"))
                .andExpect(jsonPath("$.workEnd").value("13:00"));
    }

    @Test
    void invalidAppointmentUpdate_isRefusedAndStoredAppointmentIsUnchanged() throws Exception {
        int id = createAndReturnId("/api/appointments", APPOINTMENT);
        String invalid = APPOINTMENT.replace("ROUTINE", "EMERGENCY").replace("\"durationMinutes\":30", "\"durationMinutes\":-5");

        mockMvc.perform(put("/api/appointments/" + id).contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/appointments/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("ROUTINE"))
                .andExpect(jsonPath("$.durationMinutes").value(30));
    }
}
