package com.nexusjobs.portal.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class OtpService {

    private final JavaMailSender mailSender;

    @Value("${otp.expiry-minutes:5}")
    private int expiryMinutes;

    @Value("${otp.dev-mode:true}")
    private boolean devMode;

    @Value("${spring.mail.username:noreply@nexusjobs.com}")
    private String fromEmail;

    // In-memory store: email → OTP record
    private final Map<String, OtpRecord> otpStore = new ConcurrentHashMap<>();

    private static final SecureRandom RANDOM = new SecureRandom();

    // ── Internal record ────────────────────────────────────────────
    private record OtpRecord(String code, LocalDateTime expiresAt) {
        boolean isExpired() {
            return LocalDateTime.now().isAfter(expiresAt);
        }
    }

    // ── Public API ─────────────────────────────────────────────────

    /**
     * Generate a fresh 6-digit OTP, store it, and send it to the given email.
     */
    public void generateAndSend(String email) {
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        otpStore.put(email.toLowerCase(), new OtpRecord(code, LocalDateTime.now().plusMinutes(expiryMinutes)));

        if (devMode) {
            log.info("╔══════════════════════════════════════╗");
            log.info("║  DEV-MODE OTP for {}  ║", email);
            log.info("║  Code: {}  ·  Expires in {} min     ║", code, expiryMinutes);
            log.info("╚══════════════════════════════════════╝");
        }

        sendOtpEmail(email, code);
    }

    /**
     * Validate the supplied OTP.
     * Returns true if valid; removes the entry on success (one-time use).
     */
    public boolean validate(String email, String inputCode) {
        OtpRecord record = otpStore.get(email.toLowerCase());
        if (record == null || record.isExpired()) {
            otpStore.remove(email.toLowerCase());
            return false;
        }
        if (record.code().equals(inputCode.trim())) {
            otpStore.remove(email.toLowerCase());
            return true;
        }
        return false;
    }

    /**
     * Returns the current OTP code for dev-mode display on the verify page.
     * Returns null when devMode=false or no OTP exists.
     */
    public String getDevOtp(String email) {
        if (!devMode) return null;
        OtpRecord record = otpStore.get(email.toLowerCase());
        if (record == null || record.isExpired()) return null;
        return record.code();
    }

    /**
     * Invalidate any existing OTP for this email (called on resend).
     */
    public void invalidate(String email) {
        otpStore.remove(email.toLowerCase());
    }

    // ── Private helpers ────────────────────────────────────────────

    private void sendOtpEmail(String toEmail, String code) {
        try {
            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(msg, true, "UTF-8");
            helper.setFrom(fromEmail, "Nexus Jobs");
            helper.setTo(toEmail);
            helper.setSubject("Your Nexus Jobs Login OTP — " + code);
            helper.setText(buildHtmlEmail(code), true);
            mailSender.send(msg);
            log.info("OTP email sent to {}", toEmail);
        } catch (Exception e) {
            // Don't crash the request if SMTP isn't configured — dev-mode console log is the fallback
            log.warn("Could not send OTP email to {} : {}", toEmail, e.getMessage());
        }
    }

    private String buildHtmlEmail(String code) {
        return """
            <!DOCTYPE html>
            <html>
            <body style="margin:0;padding:0;background:#0f0f1a;font-family:'Segoe UI',Arial,sans-serif;">
              <div style="max-width:480px;margin:40px auto;background:#1a1a2e;border-radius:16px;
                          border:1px solid rgba(108,99,255,.3);overflow:hidden;">
                <!-- Header -->
                <div style="background:linear-gradient(135deg,#6c63ff,#00d4aa);padding:32px;text-align:center;">
                  <h1 style="margin:0;color:#fff;font-size:1.6rem;font-weight:800;">⚡ Nexus Jobs</h1>
                  <p style="margin:6px 0 0;color:rgba(255,255,255,.85);font-size:.9rem;">Secure Login Verification</p>
                </div>
                <!-- Body -->
                <div style="padding:36px 40px;">
                  <p style="color:#c0c0d0;font-size:.95rem;margin:0 0 24px;">
                    Enter the code below to complete your sign-in. It expires in <strong style="color:#6c63ff;">%d minutes</strong>.
                  </p>
                  <!-- OTP Code Box -->
                  <div style="background:rgba(108,99,255,.12);border:2px solid rgba(108,99,255,.4);
                              border-radius:12px;text-align:center;padding:24px 0;margin:0 0 28px;">
                    <span style="font-size:2.8rem;font-weight:900;letter-spacing:12px;
                                 color:#fff;font-family:monospace;">%s</span>
                  </div>
                  <p style="color:#7a7a9a;font-size:.82rem;margin:0;">
                    If you didn't request this code, please ignore this email or
                    <a href="mailto:support@nexusjobs.com" style="color:#6c63ff;">contact support</a>.
                  </p>
                </div>
                <!-- Footer -->
                <div style="background:rgba(0,0,0,.2);padding:16px 40px;text-align:center;">
                  <p style="color:#5a5a7a;font-size:.76rem;margin:0;">© 2025 Nexus Jobs · All rights reserved</p>
                </div>
              </div>
            </body>
            </html>
            """.formatted(expiryMinutes, code);
    }
}
