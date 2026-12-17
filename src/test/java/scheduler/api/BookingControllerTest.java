package scheduler.api;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import scheduler.service.BookingService;
import scheduler.service.ResourceNotFoundException;

/**
 * Web-layer tests for the read-only booking endpoints. The service is mocked, so these tests check
 * the routes, the HTTP status codes and the exact JSON that comes out, not the database.
 * Bookings can only be created by the scheduling run (Step 5.2), so there is deliberately
 * no POST, PUT or DELETE here.
 */
@WebMvcTest(BookingController.class)
class BookingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BookingService service;

    /** A confirmed booking for an URGENT, 30-minute Cardiology appointment that was requested for 10:00. */
    private static BookingResponse booking(int id, int appointmentId, int patientId, int doctorId, String doctorName,
                                           String start, String end, boolean moved) {
        return new BookingResponse(id, appointmentId, patientId, "URGENT", "Cardiology", 30,
                "2026-10-13T10:00", doctorId, doctorName, start, end, moved);
    }

    // ---------- GET /api/bookings ----------

    @Test
    void list_returns200AndAJsonArrayOfBookings() throws Exception {
        when(service.list()).thenReturn(List.of(
                booking(2, 12, 202, 1, "Dr. Rao", "2026-10-13T10:00", "2026-10-13T10:30", false),
                booking(1, 11, 201, 2, "Dr. Shah", "2026-10-13T11:30", "2026-10-13T12:00", true)));

        mockMvc.perform(get("/api/bookings"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2))
                // first booking: confirmed exactly as requested, every field checked
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[0].appointmentId").value(12))
                .andExpect(jsonPath("$[0].patientId").value(202))
                .andExpect(jsonPath("$[0].priority").value("URGENT"))
                .andExpect(jsonPath("$[0].specialization").value("Cardiology"))
                .andExpect(jsonPath("$[0].durationMinutes").value(30))
                .andExpect(jsonPath("$[0].requestedTime").value("2026-10-13T10:00"))
                .andExpect(jsonPath("$[0].doctorId").value(1))
                .andExpect(jsonPath("$[0].doctorName").value("Dr. Rao"))
                .andExpect(jsonPath("$[0].start").value("2026-10-13T10:00"))
                .andExpect(jsonPath("$[0].end").value("2026-10-13T10:30"))
                .andExpect(jsonPath("$[0].moved").value(false))
                // second booking: moved from the requested time, and the order is kept as the service returned it
                .andExpect(jsonPath("$[1].id").value(1))
                .andExpect(jsonPath("$[1].doctorName").value("Dr. Shah"))
                .andExpect(jsonPath("$[1].start").value("2026-10-13T11:30"))
                .andExpect(jsonPath("$[1].moved").value(true));

        verify(service).list();
    }

    @Test
    void list_returnsAnEmptyArrayWhenThereAreNoBookings() throws Exception {
        when(service.list()).thenReturn(List.of());

        mockMvc.perform(get("/api/bookings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // ---------- GET /api/bookings/{id} ----------

    @Test
    void get_existingBooking_returns200WithEveryField() throws Exception {
        when(service.get(5)).thenReturn(
                booking(5, 8, 101, 3, "Dr. Rao", "2026-10-13T10:30", "2026-10-13T11:00", true));

        mockMvc.perform(get("/api/bookings/5"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.appointmentId").value(8))
                .andExpect(jsonPath("$.patientId").value(101))
                .andExpect(jsonPath("$.priority").value("URGENT"))
                .andExpect(jsonPath("$.specialization").value("Cardiology"))
                .andExpect(jsonPath("$.durationMinutes").value(30))
                .andExpect(jsonPath("$.requestedTime").value("2026-10-13T10:00"))
                .andExpect(jsonPath("$.doctorId").value(3))
                .andExpect(jsonPath("$.doctorName").value("Dr. Rao"))
                .andExpect(jsonPath("$.start").value("2026-10-13T10:30"))
                .andExpect(jsonPath("$.end").value("2026-10-13T11:00"))
                .andExpect(jsonPath("$.moved").value(true));

        verify(service).get(5);   // the ID in the URL is what reaches the service
    }

    @Test
    void get_responseHasExactlyTheTwelveFieldsAndNoEntityInternals() throws Exception {
        when(service.get(5)).thenReturn(
                booking(5, 8, 101, 3, "Dr. Rao", "2026-10-13T10:00", "2026-10-13T10:30", false));

        mockMvc.perform(get("/api/bookings/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.*", hasSize(12)))
                // a JPA entity would bring nested objects with it; the response is flat
                .andExpect(jsonPath("$.doctor").doesNotExist())
                .andExpect(jsonPath("$.appointment").doesNotExist());
    }

    @Test
    void get_unknownBooking_returns404WithTheStandardErrorBody() throws Exception {
        when(service.get(99)).thenThrow(new ResourceNotFoundException("Booking 99 not found"));

        mockMvc.perform(get("/api/bookings/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.messages[0]").value("Booking 99 not found"));
    }

    @Test
    void get_nonNumericId_returns400AndNeverReachesTheService() throws Exception {
        mockMvc.perform(get("/api/bookings/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.messages").isNotEmpty());

        verifyNoInteractions(service);
    }
}