package scheduler.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import scheduler.service.AppointmentService;
import scheduler.service.ResourceNotFoundException;

@WebMvcTest(AppointmentController.class)
class AppointmentControllerTest {

    private static final String VALID = """
            {"patientId":101,"specialization":"Cardiology","requestedTime":"2026-10-13T10:00",
             "durationMinutes":30,"priority":"URGENT","waitingMinutes":45}""";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AppointmentService service;

    private static AppointmentResponse stored(int id) {
        return new AppointmentResponse(id, 101, "Cardiology", "2026-10-13T10:00", 30, "URGENT", 45);
    }

    @Test
    void validCreate_returns201WithStoredAppointment() throws Exception {
        when(service.create(any())).thenReturn(stored(1));

        mockMvc.perform(post("/api/appointments").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.priority").value("URGENT"));
    }

    @Test
    void invalidCreate_returns400ListingProblemsAndNeverReachesTheService() throws Exception {
        String json = """
                {"patientId":101,"specialization":"Cardiology","requestedTime":"2026-10-13T10:00",
                 "durationMinutes":0,"waitingMinutes":-5}""";

        mockMvc.perform(post("/api/appointments").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages", hasItem(containsString("durationMinutes: must be greater than 0"))))
                .andExpect(jsonPath("$.messages", hasItem(containsString("priority: is required"))))
                .andExpect(jsonPath("$.messages", hasItem(containsString("waitingMinutes"))));

        verify(service, never()).create(any());
    }

    @Test
    void unknownPriorityName_returns400() throws Exception {
        mockMvc.perform(post("/api/appointments").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID.replace("URGENT", "SUPER_URGENT")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages[0]").value(containsString("priority")));
    }

    @Test
    void badDateTime_returns400() throws Exception {
        mockMvc.perform(post("/api/appointments").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID.replace("2026-10-13T10:00", "tomorrow morning")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages[0]").value(containsString("requestedTime")));
    }

    @Test
    void getExistingAppointment_returns200() throws Exception {
        when(service.get(5)).thenReturn(stored(5));

        mockMvc.perform(get("/api/appointments/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5));
    }

    @Test
    void getUnknownAppointment_returns404() throws Exception {
        when(service.get(99)).thenThrow(new ResourceNotFoundException("Appointment 99 not found"));

        mockMvc.perform(get("/api/appointments/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.messages[0]").value("Appointment 99 not found"));
    }

    @Test
    void list_returnsArray() throws Exception {
        when(service.list()).thenReturn(List.of(stored(1), stored(2), stored(3)));

        mockMvc.perform(get("/api/appointments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void validUpdate_returns200() throws Exception {
        when(service.update(anyInt(), any())).thenReturn(stored(4));

        mockMvc.perform(put("/api/appointments/4").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(4));
    }

    @Test
    void invalidUpdate_returns400AndNeverReachesTheService() throws Exception {
        mockMvc.perform(put("/api/appointments/4").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        verify(service, never()).update(anyInt(), any());
    }
}
