package com.gvp.marifariyaad.controller;

import com.gvp.marifariyaad.dto.*;
import com.gvp.marifariyaad.entity.User;
import com.gvp.marifariyaad.security.JwtService;
import com.gvp.marifariyaad.security.UserPrincipal;
import com.gvp.marifariyaad.service.AuthService;
import com.gvp.marifariyaad.util.GvpEmailValidator;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @PostMapping("/register")
    public ResponseEntity<ApiMessageResponse> register(@Valid @RequestBody RegisterRequest request) {
        authService.startRegistration(request);
        return ResponseEntity.ok(ApiMessageResponse.of(true,
                "Registration OTP sent to " + request.getEmail().trim() + ". Please verify to complete your registration."));
    }

    @PostMapping("/resend-registration-otp")
    public ResponseEntity<ApiMessageResponse> resendRegistrationOtp(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.resendRegistrationOtp(request.getEmail());
        return ResponseEntity.ok(ApiMessageResponse.of(true,
                "A new verification OTP has been sent to " + request.getEmail().trim() + "."));
    }

    @PostMapping("/verify-registration")
    public ResponseEntity<?> verifyRegistration(@Valid @RequestBody VerifyRegistrationRequest request,
                                                HttpServletResponse httpResponse) {
        User user = authService.completeRegistration(request);
        String token = jwtService.generateToken(user, false);
        long maxAge = jwtService.getExpirationSeconds(false);
        setAuthCookie(httpResponse, token, maxAge);

        Map<String, Object> body = buildAuthBody("Email verified successfully. Your account has been created.", user, token, maxAge);
        return ResponseEntity.ok(body);
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request,
                                   HttpServletResponse httpResponse) {
        // Domain validation for login – admin@gujaratvidyapith.org is also valid
        if (!GvpEmailValidator.isValid(request.getUsername().trim())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.BAD_REQUEST)
                    .body(ApiMessageResponse.of(false, GvpEmailValidator.ERROR_MESSAGE));
        }
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername().trim(), request.getPassword()));
        } catch (DisabledException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiMessageResponse.of(false, "Your account has been disabled. Please contact the administrator."));
        } catch (BadCredentialsException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiMessageResponse.of(false, "Invalid email or password."));
        }

        User user = ((UserPrincipal) authentication.getPrincipal()).getUser();
        boolean rememberMe = request.isRememberMe();
        String token = jwtService.generateToken(user, rememberMe);
        long maxAge = jwtService.getExpirationSeconds(rememberMe);
        setAuthCookie(httpResponse, token, maxAge);

        Map<String, Object> body = buildAuthBody("Login successful.", user, token, maxAge);
        return ResponseEntity.ok(body);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiMessageResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.startForgotPassword(request.getEmail());
        return ResponseEntity.ok(ApiMessageResponse.of(true,
                "A password reset OTP has been sent to " + request.getEmail().trim() + "."));
    }

    @PostMapping("/verify-reset-otp")
    public ResponseEntity<ApiMessageResponse> verifyResetOtp(@Valid @RequestBody VerifyResetOtpRequest request) {
        authService.verifyResetOtp(request.getEmail(), request.getOtp());
        return ResponseEntity.ok(ApiMessageResponse.of(true, "OTP verified. You may now set a new password."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiMessageResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiMessageResponse.of(true,
                "Password reset successful. Please login with your new password."));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiMessageResponse> logout(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        clearAuthCookie(response);
        return ResponseEntity.ok(ApiMessageResponse.of(true, "Logged out successfully."));
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiMessageResponse.of(false, "Not logged in."));
        }
        return ResponseEntity.ok(UserResponse.fromEntity(principal.getUser()));
    }

    private Map<String, Object> buildAuthBody(String message, User user, String token, long expiresIn) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("message", message);
        body.put("token", token);
        body.put("tokenType", "Bearer");
        body.put("expiresIn", expiresIn);
        body.put("user", UserResponse.fromEntity(user));
        body.put("redirect", user.getRole().name().equals("ADMIN") ? "/admin-dashboard.html" : "/dashboard.html");
        return body;
    }

    private void setAuthCookie(HttpServletResponse response, String token, long maxAgeSeconds) {
        ResponseCookie cookie = ResponseCookie.from(JwtService.AUTH_COOKIE_NAME, token)
                .httpOnly(true)
                .path("/")
                .maxAge(maxAgeSeconds)
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearAuthCookie(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(JwtService.AUTH_COOKIE_NAME, "")
                .httpOnly(true)
                .path("/")
                .maxAge(0)
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
