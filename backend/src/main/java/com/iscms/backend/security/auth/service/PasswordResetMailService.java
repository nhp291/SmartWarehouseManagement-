package com.iscms.backend.security.auth.service;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
public class PasswordResetMailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String mailUsername;
    private final String mailPassword;
    private final String mailFrom;

    public PasswordResetMailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${spring.mail.password:}") String mailPassword,
            @Value("${MAIL_FROM:}") String mailFrom
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailUsername = mailUsername;
        this.mailPassword = mailPassword;
        this.mailFrom = mailFrom;
    }

    public boolean isConfigured() {
        return StringUtils.hasText(mailUsername)
                && StringUtils.hasText(mailPassword)
                && mailSenderProvider.getIfAvailable() != null;
    }

    public boolean sendResetOtp(String toEmail, String fullName, String otpCode) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (!isConfigured() || sender == null) {
            log.info("SMTP mail is not configured; skipping email delivery for {}", toEmail);
            return false;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            String fromAddress = StringUtils.hasText(mailFrom) ? mailFrom : mailUsername;
            helper.setFrom(fromAddress);
            helper.setTo(toEmail);
            helper.setSubject("[ISCMS] Mã xác nhận khôi phục mật khẩu");
            String displayName = StringUtils.hasText(fullName) ? fullName : toEmail;
            String html = """
                    <div style="font-family: Arial, sans-serif; max-width: 520px; margin: 0 auto; padding: 24px; border: 1px solid #e5e7eb; border-radius: 12px;">
                      <h2 style="margin: 0 0 12px; color: #111827;">Khôi phục mật khẩu ISCMS</h2>
                      <p style="color: #374151; font-size: 14px;">Xin chào <strong>%s</strong>,</p>
                      <p style="color: #374151; font-size: 14px;">Bạn vừa yêu cầu đặt lại mật khẩu tài khoản ISCMS. Vui lòng nhập mã xác nhận 6 chữ số dưới đây:</p>
                      <div style="margin: 20px 0; padding: 16px; background: #f3f4f6; border-radius: 10px; text-align: center;">
                        <span style="font-size: 32px; font-weight: 700; letter-spacing: 8px; color: #1d4ed8;">%s</span>
                      </div>
                      <p style="color: #6b7280; font-size: 12px;">Mã xác nhận có hiệu lực trong vòng <strong>15 phút</strong>. Nếu bạn không thực hiện yêu cầu này, hãy bỏ qua email này.</p>
                    </div>
                    """.formatted(escapeHtml(displayName), escapeHtml(otpCode));
            helper.setText(html, true);
            sender.send(message);
            log.info("Password reset OTP email sent to {}", toEmail);
            return true;
        } catch (Exception ex) {
            log.error("Failed to send password reset OTP email to {}: {}", toEmail, ex.getMessage());
            return false;
        }
    }

    private String escapeHtml(String input) {
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
