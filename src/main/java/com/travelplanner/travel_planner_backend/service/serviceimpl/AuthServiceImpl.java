
package com.travelplanner.travel_planner_backend.service.serviceimpl;

import com.travelplanner.travel_planner_backend.dto.request.CustomerRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.request.TransportProviderRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.response.RegistrationResponse;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.ProviderType;
import com.travelplanner.travel_planner_backend.event.EmailVerificationEvent;
import com.travelplanner.travel_planner_backend.exception.BadRequestException;
import com.travelplanner.travel_planner_backend.mapper.ProfileMapper;
import com.travelplanner.travel_planner_backend.mapper.UserMapper;
import com.travelplanner.travel_planner_backend.repository.CustomerProfileRepository;
import com.travelplanner.travel_planner_backend.repository.TransportProviderProfileRepository;
import com.travelplanner.travel_planner_backend.repository.UserRepository;
import com.travelplanner.travel_planner_backend.service.AuthService;
import com.travelplanner.travel_planner_backend.service.EmailVerificationService;
import com.travelplanner.travel_planner_backend.service.FileStorageService;
import com.travelplanner.travel_planner_backend.service.StoredDocument;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final Pattern SRI_LANKAN_NIC_PATTERN =
            Pattern.compile("^([0-9]{9}[VX]|[0-9]{12})$");

    private static final String NIC_DIRECTORY = "nic";
    private static final String BUSINESS_DIRECTORY = "business";

    private final UserRepository userRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final TransportProviderProfileRepository providerProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final ProfileMapper profileMapper;
    private final FileStorageService fileStorageService;
    private final EmailVerificationService emailVerificationService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public RegistrationResponse registerCustomer(
            CustomerRegistrationRequest request) {

        checkEmailAvailable(request.email());

        User user = userRepository.save(userMapper.toUser(
                request, passwordEncoder.encode(request.password())));

        customerProfileRepository.save(
                profileMapper.toCustomerProfile(user));

        initiateEmailVerification(user);

        return userMapper.toRegistrationResponse(user);
    }

    @Override
    @Transactional
    public RegistrationResponse registerTransportProvider(
            TransportProviderRegistrationRequest request) {

        validateProviderType(request);
        validateDocuments(request);
        checkEmailAvailable(request.email());
        checkNicNumberAvailable(request.nicNumber());
        checkBusinessRegistrationNumberAvailable(
                request.businessRegistrationNumber());

        List<StoredDocument> storedDocuments = new ArrayList<>();

        try {
            String nicFrontUrl = null;
            String nicBackUrl = null;
            String businessDocumentUrl = null;

            // Only the documents relevant to the provider type are stored.
            if (request.providerType() == ProviderType.INDIVIDUAL) {

                nicFrontUrl = store(
                        request.nicFront(),
                        NIC_DIRECTORY,
                        storedDocuments);

                nicBackUrl = store(
                        request.nicBack(),
                        NIC_DIRECTORY,
                        storedDocuments);

            } else {

                businessDocumentUrl = store(
                        request.businessRegistrationDocument(),
                        BUSINESS_DIRECTORY,
                        storedDocuments);
            }

            User user = userRepository.save(userMapper.toUser(
                    request, passwordEncoder.encode(request.password())));

            providerProfileRepository.saveAndFlush(
                    profileMapper.toTransportProviderProfile(
                            request,
                            user,
                            nicFrontUrl,
                            nicBackUrl,
                            businessDocumentUrl));

            // Email verification is separate from admin approval.
            initiateEmailVerification(user);

            return userMapper.toRegistrationResponse(user);

        } catch (RuntimeException e) {

            // Do not leave orphan files behind if validation or saving fails.
            storedDocuments.forEach(doc ->
                    fileStorageService.delete(
                            doc.publicId(),
                            doc.resourceType()));

            throw e;
        }
    }

    private void initiateEmailVerification(User user) {

        String token = emailVerificationService
                .generateVerificationToken(user);

        // The verification email is sent after the transaction commits.
        eventPublisher.publishEvent(
                new EmailVerificationEvent(
                        user.getEmail(),
                        user.getFullName(),
                        token));
    }

    private String store(
            MultipartFile file,
            String folder,
            List<StoredDocument> storedDocuments) {

        StoredDocument document =
                fileStorageService.storeDocument(file, folder);

        storedDocuments.add(document);

        return document.url();
    }

    private void validateDocuments(
            TransportProviderRegistrationRequest request) {

        if (request.providerType() == ProviderType.INDIVIDUAL
                && (isMissing(request.nicFront())
                || isMissing(request.nicBack()))) {

            throw new BadRequestException(
                    "NIC front and back images are required for individual providers");
        }

        if (request.providerType() == ProviderType.BUSINESS
                && isMissing(request.businessRegistrationDocument())) {

            throw new BadRequestException(
                    "Business registration document is required for business providers");
        }
    }

    private boolean isMissing(MultipartFile file) {
        return file == null || file.isEmpty();
    }

    private void validateProviderType(
            TransportProviderRegistrationRequest request) {

        if (request.providerType() == ProviderType.INDIVIDUAL
                && isBlank(request.nicNumber())) {

            throw new BadRequestException(
                    "NIC number is required for individual providers");
        }

        if (!isBlank(request.nicNumber())) {

            String normalizedNic = request.nicNumber()
                    .trim()
                    .toUpperCase(Locale.ROOT);

            if (!SRI_LANKAN_NIC_PATTERN
                    .matcher(normalizedNic)
                    .matches()) {

                throw new BadRequestException(
                        "NIC number must be a valid Sri Lankan NIC (9 digits followed by V/X, or 12 digits)");
            }
        }

        if (request.providerType() == ProviderType.BUSINESS
                && (isBlank(request.businessName())
                || isBlank(request.businessAddress())
                || isBlank(request.businessRegistrationNumber()))) {

            throw new BadRequestException(
                    "Business name, address and registration number are required for business providers");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private void checkEmailAvailable(String email) {

        if (userRepository.existsByEmail(
                email.trim().toLowerCase(Locale.ROOT))) {

            throw new BadRequestException(
                    "Email is already registered");
        }
    }

    private void checkNicNumberAvailable(String nicNumber) {

        if (!isBlank(nicNumber)) {

            String normalizedNic = nicNumber
                    .trim()
                    .toUpperCase(Locale.ROOT);

            if (providerProfileRepository.existsByNicNumber(
                    normalizedNic)) {

                throw new BadRequestException(
                        "NIC number is already registered");
            }
        }
    }

    private void checkBusinessRegistrationNumberAvailable(
            String registrationNumber) {

        if (!isBlank(registrationNumber)) {

            String normalized = registrationNumber
                    .trim()
                    .toUpperCase(Locale.ROOT);

            if (providerProfileRepository
                    .existsByBusinessRegistrationNumber(normalized)) {

                throw new BadRequestException(
                        "Business registration number is already registered");
            }
        }
    }
}
