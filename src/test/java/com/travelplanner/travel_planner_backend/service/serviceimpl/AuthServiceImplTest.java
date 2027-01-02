
package com.travelplanner.travel_planner_backend.service.serviceimpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.travelplanner.travel_planner_backend.dto.request.CustomerRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.request.TransportProviderRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.response.RegistrationResponse;
import com.travelplanner.travel_planner_backend.entity.CustomerProfile;
import com.travelplanner.travel_planner_backend.entity.TransportProviderProfile;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.ProviderType;
import com.travelplanner.travel_planner_backend.enums.Role;
import com.travelplanner.travel_planner_backend.enums.VerificationStatus;
import com.travelplanner.travel_planner_backend.event.EmailVerificationEvent;
import com.travelplanner.travel_planner_backend.exception.BadRequestException;
import com.travelplanner.travel_planner_backend.mapper.ProfileMapper;
import com.travelplanner.travel_planner_backend.mapper.UserMapper;
import com.travelplanner.travel_planner_backend.repository.CustomerProfileRepository;
import com.travelplanner.travel_planner_backend.repository.TransportProviderProfileRepository;
import com.travelplanner.travel_planner_backend.repository.UserRepository;
import com.travelplanner.travel_planner_backend.service.EmailVerificationService;
import com.travelplanner.travel_planner_backend.service.FileStorageService;
import com.travelplanner.travel_planner_backend.service.StoredDocument;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.multipart.MultipartFile;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String NIC_ERROR =
            "NIC number must be a valid Sri Lankan NIC (9 digits followed by V/X, or 12 digits)";

    private static final String VERIFICATION_TOKEN =
            "test-verification-token";

    @Mock
    private UserRepository userRepository;

    @Mock
    private CustomerProfileRepository customerProfileRepository;

    @Mock
    private TransportProviderProfileRepository providerProfileRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private EmailVerificationService emailVerificationService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(
                userRepository,
                customerProfileRepository,
                providerProfileRepository,
                passwordEncoder,
                new UserMapper(),
                new ProfileMapper(),
                fileStorageService,
                emailVerificationService,
                eventPublisher);
    }

    // ---------- Customer registration ----------

    @Test
    void registerCustomerSucceedsAndSavesUserAndCustomerProfile() {

        CustomerRegistrationRequest request =
                new CustomerRegistrationRequest(
                        "  Ann Perera  ",
                        "  ANN@Example.COM  ",
                        "+94771234567",
                        "StrongPass123");

        UUID userId = UUID.randomUUID();

        when(userRepository.existsByEmail("ann@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("StrongPass123"))
                .thenReturn("$2a$10$encoded");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setId(userId);
                    return user;
                });

        when(emailVerificationService.generateVerificationToken(any(User.class)))
                .thenReturn(VERIFICATION_TOKEN);

        RegistrationResponse response =
                authService.registerCustomer(request);

        ArgumentCaptor<User> userCaptor =
                ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(userCaptor.capture());

        User savedUser = userCaptor.getValue();

        assertEquals("Ann Perera", savedUser.getFullName());
        assertEquals("ann@example.com", savedUser.getEmail());
        assertEquals("$2a$10$encoded", savedUser.getPassword());
        assertEquals(Role.CUSTOMER, savedUser.getRole());
        assertFalse(savedUser.isEmailVerified());

        ArgumentCaptor<CustomerProfile> profileCaptor =
                ArgumentCaptor.forClass(CustomerProfile.class);

        verify(customerProfileRepository)
                .save(profileCaptor.capture());

        assertSame(savedUser, profileCaptor.getValue().getUser());

        assertEquals(userId, response.userId());
        assertEquals("Ann Perera", response.fullName());
        assertEquals("ann@example.com", response.email());
        assertEquals(Role.CUSTOMER, response.role());
        assertFalse(response.emailVerified());

        // Verify email verification integration.
        verify(emailVerificationService)
                .generateVerificationToken(savedUser);

        verify(eventPublisher).publishEvent(
                new EmailVerificationEvent(
                        "ann@example.com",
                        "Ann Perera",
                        VERIFICATION_TOKEN));
    }

    @Test
    void registerCustomerThrowsWhenEmailAlreadyExists() {

        CustomerRegistrationRequest request =
                new CustomerRegistrationRequest(
                        "Ann Perera",
                        "  ANN@Example.COM ",
                        "+94771234567",
                        "StrongPass123");

        when(userRepository.existsByEmail("ann@example.com"))
                .thenReturn(true);

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> authService.registerCustomer(request));

        assertEquals("Email is already registered", ex.getMessage());

        verifyNoInteractions(
                passwordEncoder,
                customerProfileRepository,
                emailVerificationService,
                eventPublisher);

        verify(userRepository, never()).save(any(User.class));
    }

    // ---------- Individual transport provider ----------

    @Test
    void registerIndividualProviderStoresNicImagesAndSavesPendingProfile() {

        List<String[]> nicCases = List.of(
                new String[] {"  981234567v  ", "981234567V"},
                new String[] {"981234568x", "981234568X"},
                new String[] {"199812345678", "199812345678"});

        when(userRepository.existsByEmail(any()))
                .thenReturn(false);

        when(providerProfileRepository.existsByNicNumber(any()))
                .thenReturn(false);

        when(passwordEncoder.encode("StrongPass123"))
                .thenReturn("$2a$10$encoded");

        when(fileStorageService.storeDocument(any(), eq("nic")))
                .thenAnswer(invocation -> {

                    String filename = ((MockMultipartFile)
                            invocation.getArgument(0))
                            .getOriginalFilename();

                    String publicId =
                            "travel-planner/nic/" + filename;

                    return new StoredDocument(
                            "https://res.cloudinary.com/test/image/upload/"
                                    + publicId,
                            publicId,
                            "image");
                });

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {

                    User user = invocation.getArgument(0);
                    user.setId(UUID.randomUUID());
                    return user;
                });

        when(emailVerificationService.generateVerificationToken(any(User.class)))
                .thenReturn(VERIFICATION_TOKEN);

        for (String[] nicCase : nicCases) {

            RegistrationResponse response =
                    authService.registerTransportProvider(
                            individualRequest(
                                    "provider@example.com",
                                    nicCase[0]));

            assertEquals(Role.TRANSPORT_PROVIDER, response.role());
            assertFalse(response.emailVerified());
        }

        ArgumentCaptor<TransportProviderProfile> profileCaptor =
                ArgumentCaptor.forClass(TransportProviderProfile.class);

        verify(providerProfileRepository, times(3))
                .saveAndFlush(profileCaptor.capture());

        verify(fileStorageService, times(6))
                .storeDocument(any(), eq("nic"));

        List<TransportProviderProfile> savedProfiles =
                profileCaptor.getAllValues();

        for (int i = 0; i < nicCases.size(); i++) {

            TransportProviderProfile profile = savedProfiles.get(i);

            assertEquals(
                    ProviderType.INDIVIDUAL,
                    profile.getProviderType());

            assertEquals(
                    nicCases.get(i)[1],
                    profile.getNicNumber());

            assertEquals(
                    "https://res.cloudinary.com/test/image/upload/travel-planner/nic/nic-front.jpg",
                    profile.getNicFrontImageUrl());

            assertEquals(
                    "https://res.cloudinary.com/test/image/upload/travel-planner/nic/nic-back.png",
                    profile.getNicBackImageUrl());

            assertNull(profile.getBusinessRegistrationDocumentUrl());
            assertNull(profile.getBusinessRegistrationNumber());

            assertEquals(
                    VerificationStatus.PENDING,
                    profile.getVerificationStatus());

            assertFalse(profile.getUser().isEmailVerified());
        }

        // Verify email verification integration.
        verify(emailVerificationService, times(3))
                .generateVerificationToken(any(User.class));

        verify(eventPublisher, times(3)).publishEvent(
                new EmailVerificationEvent(
                        "provider@example.com",
                        "Kamal Perera",
                        VERIFICATION_TOKEN));
    }

    @Test
    void registerIndividualProviderThrowsWhenNicIsMissingOrBlank() {

        for (String missingNic : new String[] {null, "   "}) {

            BadRequestException ex = assertThrows(
                    BadRequestException.class,
                    () -> authService.registerTransportProvider(
                            individualRequest(
                                    "provider@example.com",
                                    missingNic)));

            assertEquals(
                    "NIC number is required for individual providers",
                    ex.getMessage());
        }

        verifyNoInteractions(
                userRepository,
                providerProfileRepository,
                passwordEncoder,
                fileStorageService,
                emailVerificationService,
                eventPublisher);
    }

    @Test
    void registerIndividualProviderThrowsWhenNicFormatIsInvalid() {

        for (String invalidNic : List.of(
                "12345",
                "981234567Z",
                "19981234567",
                "1998123456789")) {

            BadRequestException ex = assertThrows(
                    BadRequestException.class,
                    () -> authService.registerTransportProvider(
                            individualRequest(
                                    "provider@example.com",
                                    invalidNic)));

            assertEquals(NIC_ERROR, ex.getMessage());
        }

        verifyNoInteractions(
                userRepository,
                providerProfileRepository,
                passwordEncoder,
                fileStorageService,
                emailVerificationService,
                eventPublisher);
    }

    @Test
    void registerIndividualProviderThrowsWhenNicImagesAreMissing() {

        List<TransportProviderRegistrationRequest> invalidRequests =
                List.of(
                        individualRequestWithFiles(
                                null, null, null),

                        individualRequestWithFiles(
                                file("nicFront", "front.jpg"),
                                null,
                                null),

                        individualRequestWithFiles(
                                null,
                                file("nicBack", "back.png"),
                                null),

                        individualRequestWithFiles(
                                file("nicFront", "front.jpg"),
                                new MockMultipartFile(
                                        "nicBack",
                                        "back.png",
                                        "image/png",
                                        new byte[0]),
                                null),

                        individualRequestWithFiles(
                                null,
                                null,
                                file(
                                        "businessRegistrationDocument",
                                        "reg.pdf")));

        for (TransportProviderRegistrationRequest request
                : invalidRequests) {

            BadRequestException ex = assertThrows(
                    BadRequestException.class,
                    () -> authService.registerTransportProvider(request));

            assertEquals(
                    "NIC front and back images are required for individual providers",
                    ex.getMessage());
        }

        verifyNoInteractions(
                userRepository,
                providerProfileRepository,
                passwordEncoder,
                fileStorageService,
                emailVerificationService,
                eventPublisher);
    }

    @Test
    void registerIndividualProviderThrowsWhenNicAlreadyExists() {

        when(userRepository.existsByEmail("provider@example.com"))
                .thenReturn(false);

        when(providerProfileRepository.existsByNicNumber("981234567V"))
                .thenReturn(true);

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> authService.registerTransportProvider(
                        individualRequest(
                                "provider@example.com",
                                " 981234567v ")));

        assertEquals(
                "NIC number is already registered",
                ex.getMessage());

        verifyNoInteractions(
                passwordEncoder,
                fileStorageService,
                emailVerificationService,
                eventPublisher);

        verify(userRepository, never()).save(any(User.class));
        verify(providerProfileRepository, never()).saveAndFlush(any());
    }

    @Test
    void registerIndividualProviderDeletesStoredFilesWhenSecondUploadFails() {

        when(userRepository.existsByEmail(any()))
                .thenReturn(false);

        when(providerProfileRepository.existsByNicNumber(any()))
                .thenReturn(false);

        when(fileStorageService.storeDocument(any(), eq("nic")))
                .thenReturn(
                        new StoredDocument(
                                "https://res.cloudinary.com/test/image/upload/travel-planner/nic/front",
                                "travel-planner/nic/front",
                                "image"))
                .thenThrow(
                        new BadRequestException(
                                "Only JPEG, PNG and PDF files are allowed"));

        assertThrows(
                BadRequestException.class,
                () -> authService.registerTransportProvider(
                        individualRequest(
                                "provider@example.com",
                                "981234567V")));

        verify(fileStorageService)
                .delete("travel-planner/nic/front", "image");

        verify(fileStorageService, times(1))
                .delete(any(), any());

        verify(userRepository, never()).save(any(User.class));

        verify(providerProfileRepository, never())
                .saveAndFlush(any());

        verifyNoInteractions(
                emailVerificationService,
                eventPublisher);
    }

    @Test
    void registerIndividualProviderDeletesStoredFilesWhenSavingFails() {

        when(userRepository.existsByEmail(any()))
                .thenReturn(false);

        when(providerProfileRepository.existsByNicNumber(any()))
                .thenReturn(false);

        when(passwordEncoder.encode("StrongPass123"))
                .thenReturn("$2a$10$encoded");

        when(fileStorageService.storeDocument(any(), eq("nic")))
                .thenReturn(
                        new StoredDocument(
                                "https://res.cloudinary.com/test/image/upload/travel-planner/nic/front",
                                "travel-planner/nic/front",
                                "image"),

                        new StoredDocument(
                                "https://res.cloudinary.com/test/image/upload/travel-planner/nic/back",
                                "travel-planner/nic/back",
                                "image"));

        when(userRepository.save(any(User.class)))
                .thenThrow(new IllegalStateException("database down"));

        assertThrows(
                IllegalStateException.class,
                () -> authService.registerTransportProvider(
                        individualRequest(
                                "provider@example.com",
                                "981234567V")));

        verify(fileStorageService)
                .delete("travel-planner/nic/front", "image");

        verify(fileStorageService)
                .delete("travel-planner/nic/back", "image");

        verifyNoInteractions(
                emailVerificationService,
                eventPublisher);
    }

    // ---------- Business transport provider ----------

    @Test
    void registerBusinessProviderStoresRegistrationDocumentAndIgnoresNic() {

        // NIC files sent by a business provider must be ignored.
        TransportProviderRegistrationRequest request =
                new TransportProviderRegistrationRequest(
                        "Nimal Silva",
                        "biz@example.com",
                        "+94779876543",
                        "StrongPass123",
                        ProviderType.BUSINESS,
                        "",
                        "  Island Rides Pvt Ltd  ",
                        "  123 Galle Road, Colombo  ",
                        "  br-001  ",
                        "Tour vans",
                        file("nicFront", "front.jpg"),
                        file("nicBack", "back.png"),
                        new MockMultipartFile(
                                "businessRegistrationDocument",
                                "reg.pdf",
                                "application/pdf",
                                new byte[] {'%', 'P', 'D', 'F'}));

        UUID userId = UUID.randomUUID();

        when(userRepository.existsByEmail("biz@example.com"))
                .thenReturn(false);

        when(providerProfileRepository
                .existsByBusinessRegistrationNumber("BR-001"))
                .thenReturn(false);

        when(passwordEncoder.encode("StrongPass123"))
                .thenReturn("$2a$10$encoded");

        when(fileStorageService.storeDocument(any(), eq("business")))
                .thenReturn(
                        new StoredDocument(
                                "https://res.cloudinary.com/test/raw/upload/travel-planner/business/reg.pdf",
                                "travel-planner/business/reg.pdf",
                                "raw"));

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setId(userId);
                    return user;
                });

        when(emailVerificationService.generateVerificationToken(any(User.class)))
                .thenReturn(VERIFICATION_TOKEN);

        RegistrationResponse response =
                authService.registerTransportProvider(request);

        verify(providerProfileRepository, never())
                .existsByNicNumber(any());

        verify(fileStorageService, never())
                .storeDocument(any(), eq("nic"));

        ArgumentCaptor<TransportProviderProfile> profileCaptor =
                ArgumentCaptor.forClass(TransportProviderProfile.class);

        verify(providerProfileRepository)
                .saveAndFlush(profileCaptor.capture());

        TransportProviderProfile profile = profileCaptor.getValue();

        assertEquals(
                ProviderType.BUSINESS,
                profile.getProviderType());

        assertNull(profile.getNicNumber());
        assertNull(profile.getNicFrontImageUrl());
        assertNull(profile.getNicBackImageUrl());

        assertEquals(
                "https://res.cloudinary.com/test/raw/upload/travel-planner/business/reg.pdf",
                profile.getBusinessRegistrationDocumentUrl());

        assertEquals(
                "Island Rides Pvt Ltd",
                profile.getBusinessName());

        assertEquals(
                "123 Galle Road, Colombo",
                profile.getBusinessAddress());

        assertEquals(
                "BR-001",
                profile.getBusinessRegistrationNumber());

        assertEquals(
                VerificationStatus.PENDING,
                profile.getVerificationStatus());

        assertEquals(userId, response.userId());
        assertEquals(Role.TRANSPORT_PROVIDER, response.role());
        assertFalse(response.emailVerified());

        // Verify email verification integration.
        verify(emailVerificationService)
                .generateVerificationToken(profile.getUser());

        verify(eventPublisher).publishEvent(
                new EmailVerificationEvent(
                        "biz@example.com",
                        "Nimal Silva",
                        VERIFICATION_TOKEN));
    }

    @Test
    void registerBusinessProviderThrowsWhenBusinessFieldsAreMissing() {

        List<TransportProviderRegistrationRequest> invalidRequests =
                List.of(
                        new TransportProviderRegistrationRequest(
                                "Nimal Silva",
                                "biz1@example.com",
                                "+94779876543",
                                "StrongPass123",
                                ProviderType.BUSINESS,
                                null,
                                "   ",
                                "Colombo",
                                "BR-001",
                                null,
                                null,
                                null,
                                pdfFile()),

                        new TransportProviderRegistrationRequest(
                                "Nimal Silva",
                                "biz2@example.com",
                                "+94779876543",
                                "StrongPass123",
                                ProviderType.BUSINESS,
                                null,
                                "Island Rides",
                                null,
                                "BR-002",
                                null,
                                null,
                                null,
                                pdfFile()),

                        new TransportProviderRegistrationRequest(
                                "Nimal Silva",
                                "biz3@example.com",
                                "+94779876543",
                                "StrongPass123",
                                ProviderType.BUSINESS,
                                null,
                                "Island Rides",
                                "Colombo",
                                " ",
                                null,
                                null,
                                null,
                                pdfFile()));

        for (TransportProviderRegistrationRequest request
                : invalidRequests) {

            BadRequestException ex = assertThrows(
                    BadRequestException.class,
                    () -> authService.registerTransportProvider(request));

            assertEquals(
                    "Business name, address and registration number are required for business providers",
                    ex.getMessage());
        }

        verifyNoInteractions(
                userRepository,
                providerProfileRepository,
                passwordEncoder,
                fileStorageService,
                emailVerificationService,
                eventPublisher);
    }

    @Test
    void registerBusinessProviderThrowsWhenRegistrationDocumentIsMissing() {

        List<TransportProviderRegistrationRequest> invalidRequests =
                List.of(
                        businessRequestWithFiles(
                                null, null, null),

                        businessRequestWithFiles(
                                null,
                                null,
                                new MockMultipartFile(
                                        "businessRegistrationDocument",
                                        "reg.pdf",
                                        "application/pdf",
                                        new byte[0])),

                        businessRequestWithFiles(
                                file("nicFront", "front.jpg"),
                                file("nicBack", "back.png"),
                                null));

        for (TransportProviderRegistrationRequest request
                : invalidRequests) {

            BadRequestException ex = assertThrows(
                    BadRequestException.class,
                    () -> authService.registerTransportProvider(request));

            assertEquals(
                    "Business registration document is required for business providers",
                    ex.getMessage());
        }

        verifyNoInteractions(
                userRepository,
                providerProfileRepository,
                passwordEncoder,
                fileStorageService,
                emailVerificationService,
                eventPublisher);
    }

    @Test
    void registerBusinessProviderThrowsWhenBusinessRegistrationNumberAlreadyExists() {

        when(userRepository.existsByEmail("biz@example.com"))
                .thenReturn(false);

        when(providerProfileRepository
                .existsByBusinessRegistrationNumber("BR-001"))
                .thenReturn(true);

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> authService.registerTransportProvider(
                        businessRequest(
                                "biz@example.com",
                                " br-001 ")));

        assertEquals(
                "Business registration number is already registered",
                ex.getMessage());

        verifyNoInteractions(
                passwordEncoder,
                fileStorageService,
                emailVerificationService,
                eventPublisher);

        verify(userRepository, never())
                .save(any(User.class));

        verify(providerProfileRepository, never())
                .saveAndFlush(any());
    }

    // ---------- Email verification failure ----------

    @Test
    void registerCustomerDoesNotPublishEventWhenTokenGenerationFails() {

        CustomerRegistrationRequest request =
                new CustomerRegistrationRequest(
                        "Ann Perera",
                        "ann@example.com",
                        "+94771234567",
                        "StrongPass123");

        when(userRepository.existsByEmail("ann@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("StrongPass123"))
                .thenReturn("$2a$10$encoded");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setId(UUID.randomUUID());
                    return user;
                });

        when(emailVerificationService.generateVerificationToken(any(User.class)))
                .thenThrow(new IllegalStateException(
                        "Token generation failed"));

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> authService.registerCustomer(request));

        assertEquals("Token generation failed", ex.getMessage());

        verify(emailVerificationService)
                .generateVerificationToken(any(User.class));

        verifyNoInteractions(eventPublisher);
    }

    // ---------- Helpers ----------

    private TransportProviderRegistrationRequest individualRequest(
            String email,
            String nicNumber) {

        return new TransportProviderRegistrationRequest(
                "Kamal Perera",
                email,
                "+94771234567",
                "StrongPass123",
                ProviderType.INDIVIDUAL,
                nicNumber,
                null,
                null,
                null,
                "Airport transfers",
                new MockMultipartFile(
                        "nicFront",
                        "nic-front.jpg",
                        "image/jpeg",
                        new byte[] {1}),
                new MockMultipartFile(
                        "nicBack",
                        "nic-back.png",
                        "image/png",
                        new byte[] {1}),
                null);
    }

    private TransportProviderRegistrationRequest individualRequestWithFiles(
            MultipartFile nicFront,
            MultipartFile nicBack,
            MultipartFile businessDoc) {

        return new TransportProviderRegistrationRequest(
                "Kamal Perera",
                "provider@example.com",
                "+94771234567",
                "StrongPass123",
                ProviderType.INDIVIDUAL,
                "981234567V",
                null,
                null,
                null,
                "Airport transfers",
                nicFront,
                nicBack,
                businessDoc);
    }

    private TransportProviderRegistrationRequest businessRequest(
            String email,
            String regNumber) {

        return new TransportProviderRegistrationRequest(
                "Nimal Silva",
                email,
                "+94779876543",
                "StrongPass123",
                ProviderType.BUSINESS,
                null,
                "Island Rides Pvt Ltd",
                "123 Galle Road, Colombo",
                regNumber,
                "Island-wide transport",
                null,
                null,
                pdfFile());
    }

    private TransportProviderRegistrationRequest businessRequestWithFiles(
            MultipartFile nicFront,
            MultipartFile nicBack,
            MultipartFile businessDoc) {

        return new TransportProviderRegistrationRequest(
                "Nimal Silva",
                "biz@example.com",
                "+94779876543",
                "StrongPass123",
                ProviderType.BUSINESS,
                null,
                "Island Rides Pvt Ltd",
                "123 Galle Road, Colombo",
                "BR-001",
                "Island-wide transport",
                nicFront,
                nicBack,
                businessDoc);
    }

    private MockMultipartFile pdfFile() {

        return new MockMultipartFile(
                "businessRegistrationDocument",
                "reg.pdf",
                "application/pdf",
                new byte[] {1});
    }

    private MockMultipartFile file(
            String partName,
            String filename) {

        return new MockMultipartFile(
                partName,
                filename,
                "image/jpeg",
                new byte[] {1});
    }
}
