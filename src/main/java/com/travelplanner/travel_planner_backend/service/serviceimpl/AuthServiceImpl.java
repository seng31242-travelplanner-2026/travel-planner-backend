package com.travelplanner.travel_planner_backend.service.serviceimpl;

import com.travelplanner.travel_planner_backend.dto.request.CustomerRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.response.RegistrationResponse;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.exception.BadRequestException;
import com.travelplanner.travel_planner_backend.mapper.ProfileMapper;
import com.travelplanner.travel_planner_backend.mapper.UserMapper;
import com.travelplanner.travel_planner_backend.repository.CustomerProfileRepository;
import com.travelplanner.travel_planner_backend.repository.UserRepository;
import com.travelplanner.travel_planner_backend.service.AuthService;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final ProfileMapper profileMapper;

    @Override
    @Transactional
    public RegistrationResponse registerCustomer(CustomerRegistrationRequest request) {
        checkEmailAvailable(request.email());

        User user = userRepository.save(userMapper.toUser(
                request, passwordEncoder.encode(request.password())));
        customerProfileRepository.save(profileMapper.toCustomerProfile(user));

        // TODO(email-verification): after the customer is saved, generate a verification
        //  token and send the verification link to user.getEmail(). The customer must
        //  verify the email (emailVerified=true) via the link. Send it only after the
        //  transaction commits (e.g. @TransactionalEventListener(AFTER_COMMIT)).

        return userMapper.toRegistrationResponse(user);
    }

    private void checkEmailAvailable(String email) {
        if (userRepository.existsByEmail(email.trim().toLowerCase(Locale.ROOT))) {
            throw new BadRequestException("Email is already registered");
        }
    }
}
