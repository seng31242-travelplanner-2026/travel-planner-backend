package com.travelplanner.travel_planner_backend.service;

import com.travelplanner.travel_planner_backend.dto.request.CustomerRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.request.TransportProviderRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.response.RegistrationResponse;

public interface AuthService {

    RegistrationResponse registerCustomer(CustomerRegistrationRequest request);

    RegistrationResponse registerTransportProvider(
            TransportProviderRegistrationRequest request);
}
