package dk.nuuday.smrbo.shipping.services;

import dk.nuuday.smrbo.shipping.model.frontend.FrontendNotification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import javax.annotation.Nonnull;

@Service
@RequiredArgsConstructor
@Slf4j
public class FrontendNotifierService {
    @Value("${frontend-notifier-service.endpoint}")
    private String endpoint;

    private final RestTemplate restTemplate;

    public void sendNotificationToFrontend(final FrontendNotification notification) {
        log.info("Sending notification to frontend: {}", notification);
        final var exchange = restTemplate.exchange(endpoint + "/send-to-store", HttpMethod.POST, new HttpEntity<>(notification), String.class);
        if (exchange.getStatusCode() == HttpStatus.OK) {
            log.info("Result of notification to frontend {}", exchange.getBody());
        } else {
            log.info("Result of notification to frontend, HTTP status {}", exchange.getStatusCode());
        }
    }

    public void sendWorkTasksNotification(@Nonnull final Integer storeId) {
        sendNotificationToFrontend(FrontendNotification.builder()
            .type("workTasks")
            .storeId(storeId)
            .payload("update")
            .build());
    }
}
