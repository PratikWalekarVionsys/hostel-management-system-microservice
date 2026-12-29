package com.hms.fee.service;

import com.hms.fee.dto.RoomBedClientResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Component
public class RoomClient {

    private final RestClient restClient;

    public RoomClient(RestClient.Builder loadBalancedRestClientBuilder) {
        this.restClient = loadBalancedRestClientBuilder.baseUrl("http://room-service").build();
    }

    public RoomBedClientResponse getMyAllocatedBed(String authorizationHeader) {
        try {
            RoomBedClientResponse response = restClient.get()
                .uri("/api/rooms/my-bed")
                .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                .retrieve()
                .body(RoomBedClientResponse.class);

            if (response == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Empty response from room-service");
            }
            return response;
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "No room/bed allocated to this student. Select a bed first."
            );
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Unable to verify room allocation from room-service"
            );
        }
    }
}
