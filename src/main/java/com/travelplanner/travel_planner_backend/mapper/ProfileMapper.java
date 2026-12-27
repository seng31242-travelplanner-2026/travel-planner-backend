package com.travelplanner.travel_planner_backend.mapper;

import com.travelplanner.travel_planner_backend.entity.CustomerProfile;
import com.travelplanner.travel_planner_backend.entity.User;
import org.springframework.stereotype.Component;

/** Maps registration data to profile entities. */
@Component
public class ProfileMapper {

    public CustomerProfile toCustomerProfile(User user) {
        return CustomerProfile.builder().user(user).build();
    }
}
