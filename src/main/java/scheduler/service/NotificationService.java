package scheduler.service;

import com.twilio.Twilio;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final String accountSid;
    private final String authToken;
    private final String fromNumber;
    private final boolean enabled;

    public NotificationService(
            @Value("${twilio.account.sid:}") String accountSid,
            @Value("${twilio.auth.token:}") String authToken,
            @Value("${twilio.from.number:}") String fromNumber) {
        this.accountSid = accountSid;
        this.authToken = authToken;
        this.fromNumber = fromNumber;
        this.enabled = !accountSid.isBlank() && !authToken.isBlank() && !fromNumber.isBlank();
        if (this.enabled) {
            Twilio.init(accountSid, authToken);
            log.info("Twilio NotificationService ENABLED (from={})", fromNumber);
        } else {
            log.warn("Twilio credentials not set. Notifications will be logged only.");
        }
    }

    public boolean sendNotification(String toPhone, String messageBody) {
        if (toPhone == null || toPhone.isBlank()) {
            log.warn("Skipped notification: patient phone number is empty.");
            return false;
        }

        // Normalize Indian 10-digit numbers to E.164 (+91...)
        String normalized = toPhone.trim().replaceAll("\\s+", "");
        if (normalized.matches("\\d{10}")) {
            normalized = "+91" + normalized;
        }

        // If sender is WhatsApp sandbox ("whatsapp:+14155238886"), format recipient to match
        if (fromNumber.startsWith("whatsapp:") && !normalized.startsWith("whatsapp:")) {
            normalized = "whatsapp:" + normalized;
        }

        if (!enabled) {
            log.info("[NOTIFICATION - LOG ONLY] To: {} | Message: {}", normalized, messageBody);
            return false;
        }

        try {
            Message msg = Message.creator(
                    new PhoneNumber(normalized),
                    new PhoneNumber(fromNumber),
                    messageBody
            ).create();
            log.info("Twilio message sent! SID={} To={}", msg.getSid(), normalized);
            return true;
        } catch (Exception ex) {
            log.error("Failed to send Twilio message to {}: {}", normalized, ex.getMessage());
            return false;
        }
    }
}