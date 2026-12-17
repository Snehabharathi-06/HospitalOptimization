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
import scheduler.service.DoctorService;
import scheduler.service.ResourceNotFoundException;

@WebMvcTest(DoctorController.class)
class DoctorControllerTest {

    private static final String VALID = """
            {"name":"Dr. Rao","specialization":"Cardiology","workStart":"09:00","workEnd":"13:00"}""";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DoctorService service;

    private static DoctorResponse stored(int id) {
        return new DoctorResponse(id, "Dr. Rao", "Cardiology", "09:00", "13:00", false, List.of());
    }

    @Test
    void validCreate_returns201WithStoredDoctor() throws Exception {
        when(service.create(any())).thenReturn(stored(1));

        mockMvc.perform(post("/api/doctors").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Dr. Rao"))
                .andExpect(jsonPath("$.workStart").value("09:00"));
    }

    @Test
    void invalidCreate_returns400AndNeverReachesTheService() throws Exception {
        String json = """
                {"name":" ","specialization":"Cardiology","workStart":"13:00","workEnd":"09:00"}""";

        mockMvc.perform(post("/api/doctors").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages", hasItem(containsString("name"))))
                .andExpect(jsonPath("$.messages", hasItem(containsString("workStart must be before workEnd"))));

        verify(service, never()).create(any());
    }

    @Test
    void badTimeFormat_returns400() throws Exception {
        String json = """
                {"name":"Dr. Rao","specialization":"Cardiology","workStart":"nine o'clock","workEnd":"13:00"}""";

        mockMvc.perform(post("/api/doctors").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages[0]").value(containsString("workStart")));
    }

    @Test
    void invalidUnavailablePeriod_returns400() throws Exception {
        String json = """
                {"name":"Dr. Rao","specialization":"Cardiology","workStart":"09:00","workEnd":"13:00",
                 "unavailablePeriods":[{"from":"2026-10-13T12:00","to":"2026-10-13T11:00"}]}""";

        mockMvc.perform(post("/api/doctors").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages", hasItem(containsString("unavailablePeriods[0]"))));
    }

    @Test
    void getExistingDoctor_returns200() throws Exception {
        when(service.get(7)).thenReturn(stored(7));

        mockMvc.perform(get("/api/doctors/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void getUnknownDoctor_returns404() throws Exception {
        when(service.get(99)).thenThrow(new ResourceNotFoundException("Doctor 99 not found"));

        mockMvc.perform(get("/api/doctors/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.messages[0]").value("Doctor 99 not found"));
    }

    @Test
    void nonNumericId_returns400() throws Exception {
        mockMvc.perform(get("/api/doctors/abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void list_returnsArray() throws Exception {
        when(service.list()).thenReturn(List.of(stored(1), stored(2)));

        mockMvc.perform(get("/api/doctors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void validUpdate_returns200() throws Exception {
        when(service.update(anyInt(), any())).thenReturn(stored(3));

        mockMvc.perform(put("/api/doctors/3").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3));
    }

    @Test
    void invalidUpdate_returns400AndNeverReachesTheService() throws Exception {
        mockMvc.perform(put("/api/doctors/3").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        verify(service, never()).update(anyInt(), any());
    }
}
