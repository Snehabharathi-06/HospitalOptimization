package scheduler.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(SchedulingController.class)
class SchedulingControllerTest {

    private static final String URL = "/api/scheduling/preview";

    private static final String RAO = """
            {"doctorId":1,"name":"Dr. Rao","specialization":"Cardiology","workStart":"09:00","workEnd":"13:00"}""";

    @Autowired
    private MockMvc mockMvc;

    // ---------- helpers ----------

    private static String appointment(int id, String priority, int duration, int waiting, String requestedTime) {
        return """
                {"appointmentId":%d,"patientId":%d,"specialization":"Cardiology","requestedTime":"%s",
                 "durationMinutes":%d,"priority":"%s","waitingMinutes":%d}"""
                .formatted(id, 100 + id, requestedTime, duration, priority, waiting);
    }

    private static String body(String appointments, String doctors) {
        return "{\"appointments\":[" + appointments + "],\"doctors\":[" + doctors + "]}";
    }

    private ResultActions postJson(String json) throws Exception {
        return mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // ---------- valid requests ----------

    @Test
    void validRequest_returnsResultsInPriorityOrderWithSlots() throws Exception {
        String json = body(
                appointment(1, "ROUTINE", 30, 120, "2026-10-13T10:00") + ","
                        + appointment(2, "EMERGENCY", 30, 5, "2026-10-13T10:00"),
                RAO);

        postJson(json)
                .andExpect(status().isOk())
                // emergency is scheduled first and gets the requested time
                .andExpect(jsonPath("$[0].appointmentId").value(2))
                .andExpect(jsonPath("$[0].status").value("BOOKED"))
                .andExpect(jsonPath("$[0].doctorName").value("Dr. Rao"))
                .andExpect(jsonPath("$[0].start").value("2026-10-13T10:00"))
                .andExpect(jsonPath("$[0].moved").value(false))
                // routine request wanted 10:00 too, so it is moved to the next free slot
                .andExpect(jsonPath("$[1].appointmentId").value(1))
                .andExpect(jsonPath("$[1].start").value("2026-10-13T10:30"))
                .andExpect(jsonPath("$[1].end").value("2026-10-13T11:00"))
                .andExpect(jsonPath("$[1].moved").value(true));
    }

    @Test
    void doctorOnLeave_requestIsReportedAsNotBooked() throws Exception {
        String doctorOnLeave = """
                {"doctorId":1,"name":"Dr. Rao","specialization":"Cardiology",
                 "workStart":"09:00","workEnd":"13:00","onLeave":true}""";

        postJson(body(appointment(1, "URGENT", 30, 0, "2026-10-13T10:00"), doctorOnLeave))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("NOT_BOOKED"))
                .andExpect(jsonPath("$[0].message").value(containsString("no free slot")));
    }

    @Test
    void unavailablePeriodInRequest_isRespectedByTheEngine() throws Exception {
        String doctor = """
                {"doctorId":1,"name":"Dr. Rao","specialization":"Cardiology","workStart":"09:00","workEnd":"13:00",
                 "unavailablePeriods":[{"from":"2026-10-13T10:00","to":"2026-10-13T11:10"}]}""";

        postJson(body(appointment(1, "ROUTINE", 30, 0, "2026-10-13T10:00"), doctor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].start").value("2026-10-13T11:10"));
    }

    // ---------- invalid requests (all must be HTTP 400 with a clear message) ----------

    @Test
    void invalidPriorityName_returns400() throws Exception {
        postJson(body(appointment(1, "SUPER_URGENT", 30, 0, "2026-10-13T10:00"), RAO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.messages[0]").value(containsString("appointments[0].priority")));
    }

    @Test
    void nonPositiveDuration_returns400() throws Exception {
        postJson(body(appointment(1, "ROUTINE", 0, 0, "2026-10-13T10:00"), RAO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages[0]").value(containsString("durationMinutes: must be greater than 0")));
    }

    @Test
    void invalidDateTime_returns400() throws Exception {
        postJson(body(appointment(1, "ROUTINE", 30, 0, "tomorrow morning"), RAO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages[0]").value(containsString("appointments[0].requestedTime")));
    }

    @Test
    void missingRequiredFields_returns400ListingEveryProblem() throws Exception {
        String json = """
                {"appointments":[{"appointmentId":1}],
                 "doctors":[{"doctorId":1,"name":"Dr. Rao","specialization":"Cardiology","workStart":"13:00","workEnd":"09:00"}]}""";

        postJson(json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages", hasItem(containsString("appointments[0].patientId"))))
                .andExpect(jsonPath("$.messages", hasItem(containsString("appointments[0].priority"))))
                .andExpect(jsonPath("$.messages", hasItem(containsString("workStart must be before workEnd"))));
    }

    @Test
    void emptyLists_return400() throws Exception {
        postJson("{\"appointments\":[],\"doctors\":[]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages.length()").value(2));
    }

    @Test
    void wrongTypeForNumber_returns400() throws Exception {
        String json = body(appointment(1, "ROUTINE", 30, 0, "2026-10-13T10:00")
                .replace("\"durationMinutes\":30", "\"durationMinutes\":\"abc\""), RAO);

        postJson(json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages[0]").value(containsString("durationMinutes")));
    }

    @Test
    void malformedJson_returns400() throws Exception {
        postJson("{ this is not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void emptyBody_returns400() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }
}
