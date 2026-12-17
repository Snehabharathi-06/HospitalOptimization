package scheduler.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final String fromEmail;
    private final boolean enabled;

    public EmailService(
            JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String fromEmail) {
        this.mailSender = mailSender;
        this.fromEmail = fromEmail;
        this.enabled = fromEmail != null && !fromEmail.isBlank();
        if (this.enabled) {
            log.info("EmailService ENABLED (from={})", fromEmail);
        } else {
            log.warn("MAIL_USERNAME not set. Emails will be logged only.");
        }
    }

    public boolean sendEmail(String toEmail, String subject, String body) {
        if (toEmail == null || toEmail.isBlank() || !toEmail.contains("@")) {
            log.warn("Skipped email: invalid recipient address '{}'", toEmail);
            return false;
        }
        if (!enabled) {
            log.info("[EMAIL - LOG ONLY] To: {} | Subject: {} | Body: {}", toEmail, subject, body);
            return false;
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(fromEmail);
            msg.setTo(toEmail.trim());
            msg.setSubject(subject);
            msg.setText(body);
            mailSender.send(msg);
            log.info("Email sent successfully to {}", toEmail);
            return true;
        } catch (Exception ex) {
            log.error("Failed to send email to {}: {}", toEmail, ex.getMessage());
            return false;
        }
    }
}