package com.travelplanner.travel_planner_backend.repository;

import com.travelplanner.travel_planner_backend.entity.TransportProviderProfile;
import com.travelplanner.travel_planner_backend.enums.VerificationStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransportProviderProfileRepository
        extends JpaRepository<TransportProviderProfile, UUID> {

    boolean existsByNicNumber(String nicNumber);

    boolean existsByBusinessRegistrationNumber(String businessRegistrationNumber);

    @Query("SELECT p FROM TransportProviderProfile p JOIN FETCH p.user u "
            + "WHERE p.verificationStatus = :status AND u.emailVerified = true")
    List<TransportProviderProfile> findByVerificationStatusAndEmailVerified(
            @Param("status") VerificationStatus status);

    @Query("SELECT p FROM TransportProviderProfile p JOIN FETCH p.user WHERE p.id = :id")
    Optional<TransportProviderProfile> findByIdWithUser(@Param("id") UUID id);
}
