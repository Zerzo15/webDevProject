package com.example.webApplication.Controller;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.ChangePasswordRequest;
import com.example.webApplication.Dto.LoginRequest;
import com.example.webApplication.Dto.ProfileResponse;
import com.example.webApplication.Dto.RefreshTokenRequest;
import com.example.webApplication.Dto.RegisterRequest;
import com.example.webApplication.Dto.ResendVerificationRequest;
import com.example.webApplication.Dto.TokenRespond;
import com.example.webApplication.Dto.UpdateProfileRequest;
import com.example.webApplication.Dto.UserDto;
import com.example.webApplication.Dto.VerifyEmailRequest;
import com.example.webApplication.Service.LoginRateLimiter;
import com.example.webApplication.Service.OtpService;
import com.example.webApplication.Service.RefreshTokenService;
import com.example.webApplication.Service.UserService;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/user")
public class UserController {
    
    private final UserService userService;
    private final RefreshTokenService refreshService;
    private final OtpService otpService;
    private final LoginRateLimiter loginRateLimiter;

    @Value("${security.refresh-cookie-secure:true}")
    private boolean refreshCookieSecure;

    public UserController(
            UserService userService,
            RefreshTokenService refreshService,
            OtpService otpService,
            LoginRateLimiter loginRateLimiter) {
        this.userService = userService;
        this.refreshService = refreshService;
        this.otpService = otpService;
        this.loginRateLimiter = loginRateLimiter;
    }

    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody RegisterRequest request) {
        UserDto savedUser = userService.registerUser(request);
        return ResponseEntity.ok(savedUser); 
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Map<String, String>> verifyEmail(@RequestBody VerifyEmailRequest request) {
        otpService.verifyEmail(request);
        return ResponseEntity.ok(Map.of("message", "Email verified successfully. You can now log in."));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<Map<String, String>> resendVerification(@RequestBody ResendVerificationRequest request) {
        otpService.resendOtp(request);
        return ResponseEntity.ok(Map.of("message", "If an unverified account exists for this email, a verification code has been sent."));
    }

    @PostMapping("/login")
    public ResponseEntity<TokenRespond> loginUser(
            @RequestBody LoginRequest loginRequest,
            HttpServletRequest request) {
        String rateLimitKey = rateLimitKey(request, loginRequest);
        loginRateLimiter.checkAllowed(rateLimitKey);

        TokenRespond successMessage;
        try {
            successMessage = userService.loginUser(loginRequest);
        } catch (BadCredentialsException ex) {
            loginRateLimiter.recordFailure(rateLimitKey);
            throw ex;
        }

        loginRateLimiter.recordSuccess(rateLimitKey);
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, refreshCookie(successMessage.refreshToken()).toString())
            .body(successMessage);
    }

    private static String rateLimitKey(HttpServletRequest request, LoginRequest loginRequest) {
        String ip = request == null || request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
        String loginId = loginRequest == null || loginRequest.loginId() == null
            ? ""
            : loginRequest.loginId().trim().toLowerCase();
        return ip + "|" + loginId;
    }  

    @PostMapping("/refresh-token")       
    public ResponseEntity<TokenRespond> refreshToken(
            @CookieValue(name = "refresh_token", required = false) String rawToken) {
        TokenRespond success = refreshService.refreshToken(new RefreshTokenRequest(rawToken));
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, refreshCookie(success.refreshToken()).toString())
            .body(success);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = "refresh_token", required = false) String rawToken) {
        if (rawToken != null && !rawToken.isBlank()) {
            refreshService.logout(rawToken);
        }

        ResponseCookie clearCookie = ResponseCookie.from("refresh_token", "")
            .httpOnly(true)
            .secure(refreshCookieSecure)
            .sameSite("Strict")
            .path("/api/user")
            .maxAge(0)
            .build();
        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, clearCookie.toString())
            .build();
    }

    @GetMapping("/me")
    public ResponseEntity<ProfileResponse> getCurrentProfile(Authentication authentication) {
        return ResponseEntity.ok(userService.getCurrentProfile(authentication.getName()));
    }

    @PatchMapping("/me")
    public ResponseEntity<ProfileResponse> updateCurrentProfile(
            Authentication authentication,
            @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(
            userService.updateCurrentProfile(authentication.getName(), request)
        );
    }

    @PostMapping("/me/change-password")
    public ResponseEntity<Void> changePassword(
            Authentication authentication,
            @RequestBody ChangePasswordRequest request) {
        userService.changePassword(authentication.getName(), request);
        return ResponseEntity.noContent().build();
    }

    private ResponseCookie refreshCookie(String token) {
        return ResponseCookie.from("refresh_token", token)
            .httpOnly(true)
            .secure(refreshCookieSecure)
            .sameSite("Strict")
            .path("/api/user")
            .maxAge(refreshService.getRefreshTokenTtl())
            .build();
    }
}
