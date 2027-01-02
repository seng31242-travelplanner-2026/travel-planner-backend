package com.travelplanner.travel_planner_backend.repository;

import com.travelplanner.travel_planner_backend.entity.CustomerProfile;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerProfileRepository extends JpaRepository<CustomerProfile, UUID> {
}
