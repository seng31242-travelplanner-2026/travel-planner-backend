
package com.travelplanner.travel_planner_backend.controller;

import com.travelplanner.travel_planner_backend.dto.request.CustomerRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.request.TransportProviderRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.response.ApiResponse;
import com.travelplanner.travel_planner_backend.dto.response.RegistrationResponse;
import com.travelplanner.travel_planner_backend.enums.Role;
import com.travelplanner.travel_planner_backend.service.AuthService;
import com.travelplanner.travel_planner_backend.service.EmailVerificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;

    @PostMapping("/register/customer")
    public ResponseEntity<ApiResponse<RegistrationResponse>> registerCustomer(
            @Valid @RequestBody CustomerRegistrationRequest request) {

        RegistrationResponse response =
                authService.registerCustomer(request);

        String message = response.emailVerified()
                ? "Customer registered successfully"
                : "Registration submitted. Please verify your email address to complete registration.";

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(message, response));
    }

    /**
     * Multipart form-data request.
     * INDIVIDUAL providers send nicNumber, nicFront and nicBack.
     * BUSINESS providers send businessName, businessAddress,
     * businessRegistrationNumber and businessRegistrationDocument.
     */
    @PostMapping(
            value = "/register/transport-provider",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<RegistrationResponse>> registerTransportProvider(
            @Valid @ModelAttribute TransportProviderRegistrationRequest request) {

        RegistrationResponse response =
                authService.registerTransportProvider(request);

        String message = response.emailVerified()
                ? "Transport provider registered successfully"
                : "Registration submitted. Please verify your email address. "
                + "Once verified, an admin will review and approve your account.";

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(message, response));
    }

    @GetMapping("/verify-email")
    public ResponseEntity<ApiResponse<Void>> verifyEmail(
            @RequestParam("token") String token) {

        Role role = emailVerificationService.verifyEmail(token);

        String message;

        if (role == Role.TRANSPORT_PROVIDER) {

            message = "Email verified. Transport provider registered "
                    + "successfully. Your profile is pending admin approval.";

        } else {

            message = "Email verified. Customer registered successfully.";
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Referrer-Policy", "no-referrer")
                .body(ApiResponse.<Void>success(message, null));
    }
}
