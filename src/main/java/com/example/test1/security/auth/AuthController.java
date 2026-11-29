package com.example.test1.security.auth;

import com.example.test1.email.EmailDTO.VerifyEmailRequest;
import com.example.test1.security.auth.AuthDTO.ForgotPasswordRequest;
import com.example.test1.security.auth.AuthDTO.ResendVerificationRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final AuthService authService;
    private final ResendVerificationService resendVerificationService;
    private final PasswordRecoveryService passwordRecoveryService;

    public AuthController(
            AuthService authService,
            ResendVerificationService resendVerificationService,
            PasswordRecoveryService passwordRecoveryService
    ) {
        this.authService = authService;
        this.resendVerificationService = resendVerificationService;
        this.passwordRecoveryService = passwordRecoveryService;
    }

    @PostMapping("/signup")
    public ResponseEntity<AuthDTO.SignUpResponse> signup(
            @RequestBody AuthDTO.SignUpRequest request
    ) {
        return ResponseEntity.status(HttpStatus.OK).body(authService.signUp(request));
    }

    @PostMapping("/login")
    public ResponseEntity<String> logIn(@RequestBody AuthDTO.LogIn request) {
        return ResponseEntity.ok(authService.logIn(request));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Map<String, Object>> verifyEmail(
            @RequestBody VerifyEmailRequest request
    ) {
        boolean verified = authService.verifyEmail(request.email(), request.code());
        if (!verified) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Invalid or expired code"
            ));
        }
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Email verified successfully"
        ));
    }

    @PostMapping("/resend-verification-code")
    public ResponseEntity<Map<String, Object>> resendCode(
            @RequestBody ResendVerificationRequest request
    ) {
        resendVerificationService.resendVerificationCode(request.email());
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "If this account is awaiting verification, "
                        + "a new code will be sent when allowed."
        ));
    }

    // The first screen in the forgot-password flow: CheckEmail.
    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, Object>> forgotPassword(
            @RequestBody ForgotPasswordRequest request
    ) {
        log.info("DAWAKOM_RESET: POST /api/auth/forgot-password received");
        passwordRecoveryService.requestResetCode(request.email());
        log.info("DAWAKOM_RESET: /forgot-password handler finished");
        return resetCodeRequestResponse();
    }

    @PostMapping("/resend-reset-code")
    public ResponseEntity<Map<String, Object>> resendResetCode(
            @RequestBody ForgotPasswordRequest request
    ) {
        log.info("DAWAKOM_RESET: POST /api/auth/resend-reset-code received");
        passwordRecoveryService.requestResetCode(request.email());
        return resetCodeRequestResponse();
    }

    // Intentionally generic: do not reveal whether an account exists.
    private ResponseEntity<Map<String, Object>> resetCodeRequestResponse() {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "If this email belongs to an eligible account, "
                        + "a reset code will be sent when allowed."
        ));
    }

    // DTOs only for the password-recovery flow.
    public record VerifyResetCodeRequest(String email, String code) {}
    public record ResetPasswordRequest(
            String email,
            String resetToken,
            String newPassword
    ) {}

    @PostMapping("/verify-reset-code")
    public ResponseEntity<Map<String, Object>> verifyResetCode(
            @RequestBody VerifyResetCodeRequest request
    ) {
        var resetToken = passwordRecoveryService.verifyResetCode(
                request.email(), request.code()
        );
        if (resetToken.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Invalid or expired code"
            ));
        }
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Code verified successfully",
                "resetToken", resetToken.get()
        ));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, Object>> resetPassword(
            @RequestBody ResetPasswordRequest request
    ) {
        boolean updated = passwordRecoveryService.resetPassword(
                request.email(), request.resetToken(), request.newPassword()
        );
        if (!updated) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Invalid or expired reset token, or invalid password"
            ));
        }
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Password changed successfully"
        ));
    }

    @GetMapping ("/me")
    public ResponseEntity<AuthDTO.LogInResponse> getLogInData(Authentication authentication){
        String email = authentication.getName();
        return ResponseEntity.status(HttpStatus.OK).body(authService.getLogInData(email));
    } 
}
