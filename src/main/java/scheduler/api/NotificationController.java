package scheduler.api;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import scheduler.service.EmailService;
import scheduler.service.NotificationService;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final EmailService emailService;

    public NotificationController(NotificationService notificationService, EmailService emailService) {
        this.notificationService = notificationService;
        this.emailService = emailService;
    }

    @PostMapping("/send")
    public NotificationResponse send(@RequestBody NotificationRequest request) {
        boolean sent = notificationService.sendNotification(request.phone(), request.message());
        return new NotificationResponse(sent, sent ? "DELIVERED_TO_TWILIO" : "LOGGED_ONLY");
    }

    @PostMapping("/email")
    public NotificationResponse sendEmail(@RequestBody EmailRequest request) {
        boolean sent = emailService.sendEmail(request.email(), request.subject(), request.message());
        return new NotificationResponse(sent, sent ? "EMAIL_SENT" : "LOGGED_ONLY");
    }

    public static record NotificationRequest(String phone, String message) {}
    public static record EmailRequest(String email, String subject, String message) {}
    public static record NotificationResponse(boolean sent, String status) {}
}