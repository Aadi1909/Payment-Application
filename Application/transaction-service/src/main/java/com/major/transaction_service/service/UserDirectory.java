package com.major.transaction_service.service;

import org.json.simple.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * Looks up a user's email address from user-service so notifications
 * go to the real sender and receiver instead of hardcoded addresses.
 */
@Component
public class UserDirectory {

    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${user-service.url:http://localhost:10001}")
    private String userServiceUrl;

    @Value("${user-service.client-id:txn-service}")
    private String clientId;

    @Value("${user-service.client-secret:}")
    private String clientSecret;

    public String findEmail(String username) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setBasicAuth(clientId, clientSecret);
            ResponseEntity<JSONObject> response = restTemplate.exchange(
                    userServiceUrl + "/user/username/" + username,
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    JSONObject.class);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return (String) response.getBody().get("email");
            }
        } catch (RestClientException e) {
            // Email lookup must never break a payment; notification is best-effort
        }
        return null;
    }
}
