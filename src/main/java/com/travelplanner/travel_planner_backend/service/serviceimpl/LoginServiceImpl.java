package com.travelplanner.travel_planner_backend.service.serviceimpl;

import com.travelplanner.travel_planner_backend.dto.request.LoginRequest;
import com.travelplanner.travel_planner_backend.dto.response.LoginResponse;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.exception.ForbiddenException;
import com.travelplanner.travel_planner_backend.exception.UnauthorizedException;
import com.travelplanner.travel_planner_backend.repository.UserRepository;
import com.travelplanner.travel_planner_backend.service.LoginService;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LoginServiceImpl implements LoginService {

    private static final String INVALID_CREDENTIALS = "Invalid email or password";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public LoginResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UnauthorizedException(INVALID_CREDENTIALS));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new UnauthorizedException(INVALID_CREDENTIALS);
        }
        if (!user.isEmailVerified()) {
            throw new ForbiddenException("Please verify your email before logging in");
        }

        return new LoginResponse(user.getId(), user.getFullName(),
                user.getEmail(), user.getRole());
    }
}