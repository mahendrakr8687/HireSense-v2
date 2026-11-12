package in.hiresense.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Email service for Auth Service.
 * Replaces legacy MailUtil and MailConfig classes.
 * SMTP credentials are loaded from environment variables (never hardcoded).
 *
 * Email sending is async and failures are logged but do not block the main flow.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final String fromEmail;

    public EmailService(JavaMailSender mailSender,
                        @Value("${spring.mail.username}") String fromEmail) {
        this.mailSender = mailSender;
        this.fromEmail = fromEmail;
    }

    /**
     * Send a plain-text email. Mirrors legacy MailUtil.sendTextEmail().
     */
    public void sendTextEmail(String to, String subject, String body) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
            log.info("Email sent to {} with subject: {}", to, subject);
        } catch (MailException e) {
            log.error("Failed to send email to {}: {}", to, e.getMessage());
            // Email failures are logged but do not propagate to caller
        }
    }

    /**
     * Send OTP for registration.
     * Mirrors legacy SendRegisterOTPServlet behavior.
     */
    public void sendRegistrationOtp(String name, String email, String otp) {
        String subject = "Your OTP for HireSense Registration";
        String body = "Hi " + name + ",\n\nYour OTP to complete registration is: " + otp
                     + "\n\nThis OTP expires in 5 minutes.\n\nRegards,\nHireSense Team";
        sendTextEmail(email, subject, body);
    }

    /**
     * Send account action notification (block/unblock).
     * Activates the legacy MailUtil.sendAccountActionNotice() which was defined but never called.
     */
    public void sendAccountActionNotice(String email, String userName, String action) {
        String subject = "Account Update - HireSense";
        String body;

        switch (action.toLowerCase()) {
            case "blocked":
                body = "Hello " + userName + ",\n\n"
                     + "Your account on HireSense has been blocked due to policy violations or suspicious activity.\n"
                     + "Please contact support for more details.\n\n"
                     + "Regards,\nAdmin Team";
                break;
            case "unblocked":
                body = "Hello " + userName + ",\n\n"
                     + "Your account has been unblocked and you may now access all services again.\n"
                     + "Thank you for your patience.\n\n"
                     + "Regards,\nAdmin Team";
                break;
            default:
                body = "Hello " + userName + ",\n\n"
                     + "There has been an update to your HireSense account: " + action + ".\n\n"
                     + "Regards,\nAdmin Team";
                break;
        }

        sendTextEmail(email, subject, body);
    }
}
