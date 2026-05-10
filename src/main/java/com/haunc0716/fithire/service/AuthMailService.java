package com.haunc0716.fithire.service;

import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.configuration.MailProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AuthMailService {

    private final JavaMailSender mailSender;
    private final MailProperties mailProperties;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    public void sendGoogleInitialPassword(User user, String rawPassword) {
        String fullName = resolveDisplayName(user);
        String subject = "FitHire - Mật khẩu đăng nhập ban đầu";
        String body = String.format(
                "Xin chào %s,%n%n"
                        + "Tài khoản FitHire của bạn vừa được tạo bằng Google.%n"
                        + "Bạn có thể đăng nhập bằng email/mật khẩu với thông tin sau:%n%n"
                        + "Email: %s%n"
                        + "Mật khẩu tạm thời: %s%n%n"
                        + "Vui lòng đổi mật khẩu sau khi xác thực email và đăng nhập thành công.%n%n"
                        + "Trân trọng,%n"
                        + "Đội ngũ FitHire",
                fullName,
                user.getEmail(),
                rawPassword
        );

        sendTextEmail(user.getEmail(), subject, body);
    }

    public void sendEmailVerificationCode(User user, String verificationCode, long expirationMinutes) {
        String fullName = resolveDisplayName(user);
        String subject = "FitHire - Mã xác thực email";
        String body = String.format(
                "Xin chào %s,%n%n"
                        + "Mã xác thực email của bạn là: %s%n"
                        + "Mã có hiệu lực trong %d phút.%n%n"
                        + "Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email.%n%n"
                        + "Trân trọng,%n"
                        + "Đội ngũ FitHire",
                fullName,
                verificationCode,
                expirationMinutes
        );

        sendTextEmail(user.getEmail(), subject, body);
    }

    public void sendPasswordResetToken(User user, String rawToken, long expirationMinutes) {
        String fullName = resolveDisplayName(user);
        String subject = "FitHire - Mã đặt lại mật khẩu";
        String body = String.format(
                "Xin chào %s,%n%n"
                        + "Bạn vừa yêu cầu đặt lại mật khẩu.%n"
                        + "Mã đặt lại mật khẩu: %s%n"
                        + "Mã có hiệu lực trong %d phút.%n%n"
                        + "Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email.%n%n"
                        + "Trân trọng,%n"
                        + "Đội ngũ FitHire",
                fullName,
                rawToken,
                expirationMinutes
        );

        sendTextEmail(user.getEmail(), subject, body);
    }

    private String resolveDisplayName(User user) {
        return StringUtils.hasText(user.getFullName()) ? user.getFullName() : user.getEmail();
    }

    private void sendTextEmail(String to, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(resolveFromAddress());
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
    }

    private String resolveFromAddress() {
        if (StringUtils.hasText(mailProperties.getFrom())) {
            return mailProperties.getFrom().trim();
        }
        if (StringUtils.hasText(mailUsername)) {
            return mailUsername.trim();
        }
        throw new IllegalStateException("Thiếu địa chỉ gửi mail. Hãy cấu hình app.mail.from hoặc spring.mail.username.");
    }
}
