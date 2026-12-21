package dk.nuuday.smrbo.shipping.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dk.nuuday.smrbo.platform.authentication.TokenProviderService;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.shipping.entities.ShipmentCallback;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentUpdate;
import dk.nuuday.smrbo.shipping.repositories.ShipmentCallbackRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class ShipmentCallbackService {

    private final TokenProviderService tokenProviderService;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final ShipmentCallbackRepository shipmentCallbackRepository;

    @Async("callbackSenderPool")
    public void sendShipmentCallback(@NotNull final CustomerShipmentUpdate shipmentUpdate, String callbackUrl) throws InputErrorException {

        String payload = toJson(shipmentUpdate);
        ShipmentCallback shipmentCallback = ShipmentCallback.builder()
            .callbackUrl(callbackUrl)
            .payload(payload)
            .retryCount(0)
            .build();
        shipmentCallbackRepository.save(shipmentCallback);

        invokeCallback(shipmentUpdate, shipmentCallback);
    }

    private void invokeCallback(@NotNull CustomerShipmentUpdate shipmentUpdate, @NotNull ShipmentCallback shipmentCallback) {
        try {

            var headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setAccept(List.of(MediaType.ALL));

            final var callbackUrl = shipmentCallback.getCallbackUrl();

            var token = tokenProviderService.getBearerTokenForUrl(callbackUrl);
            token.ifPresent(headers::setBearerAuth);

            token.ifPresent(s -> log.info("Using the token {} for callback to {}", s, callbackUrl));

            log.info("Sending callback to {} containing update {}", callbackUrl, shipmentUpdate);
            final var callbackResult = restTemplate.exchange(callbackUrl, HttpMethod.POST, new HttpEntity<>(shipmentUpdate, headers), String.class);
            log.info("Response from callback url: {}", callbackResult);

            if (callbackResult.getStatusCode().equals(HttpStatus.OK)) {
                log.info("Callback success: {}", callbackResult.getBody());
                shipmentCallbackRepository.deleteById(shipmentCallback.getId());
            } else {
                log.info("Callback failed - " + callbackResult.getStatusCode());
                updatePaymentConfirmationRequest(shipmentCallback);
            }
        } catch (Exception e) {
            log.info("Callback failed - " + e.getMessage());
            updatePaymentConfirmationRequest(shipmentCallback);
        }
    }

    private void updatePaymentConfirmationRequest(final ShipmentCallback shipmentCallback) {
        var callbackOptional = shipmentCallbackRepository.findById(shipmentCallback.getId());
        if (callbackOptional.isPresent()) {
            final var callback = callbackOptional.get();
            final int retryCount = callback.getRetryCount() + 1;
            callback.setRetryCount(retryCount);
            shipmentCallbackRepository.save(callback);
            log.info("Retry count changed to {} for callback request {}", retryCount, callback.getId());
        }
    }

    @Scheduled(fixedDelayString = "10000")
    public void retry() {
        for (final var shipmentCallback : shipmentCallbackRepository.findByRetryCountAndLastModifiedAt()) {
            try {
                invokeCallback(parseJson(shipmentCallback.getPayload()), shipmentCallback);
            } catch (InputErrorException e) {
                log.info("Retry failed - " + e.getMessage());
            }
        }
    }

    private CustomerShipmentUpdate parseJson(final String json) throws InputErrorException {
        try {
            return objectMapper.readValue(json, CustomerShipmentUpdate.class);
        } catch (Exception e) {
            throw new InputErrorException("Error while parsing event payload");
        }
    }

    private String toJson(final Object object) throws InputErrorException {
        try {
            return object == null ? null : objectMapper.writeValueAsString(object);
        } catch (JsonProcessingException e) {
            throw new InputErrorException("Problem with object mapper");
        }
    }
}
