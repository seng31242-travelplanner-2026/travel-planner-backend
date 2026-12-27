package com.travelplanner.travel_planner_backend.controller;

import com.travelplanner.travel_planner_backend.dto.request.CustomerRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.response.ApiResponse;
import com.travelplanner.travel_planner_backend.dto.response.RegistrationResponse;
import com.travelplanner.travel_planner_backend.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    // TODO(email-verification): add a GET /api/auth/verify-email?token=... endpoint here
    //  that validates the token and marks the user's emailVerified=true. Also consider
    //  a resend-verification endpoint, and blocking login until the email is verified.

    @PostMapping("/register/customer")
    public ResponseEntity<ApiResponse<RegistrationResponse>> registerCustomer(
            @Valid @RequestBody CustomerRegistrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Customer registered successfully", authService.registerCustomer(request)));
    }
}
