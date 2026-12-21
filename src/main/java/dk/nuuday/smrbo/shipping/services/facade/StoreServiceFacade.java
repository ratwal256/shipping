package dk.nuuday.smrbo.shipping.services.facade;

import dk.nuuday.smrbo.model.store.StoreDetails;
import dk.nuuday.smrbo.store.StoreManagementApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class StoreServiceFacade {
    private final StoreManagementApi storeManagementApi;

    @Cacheable(cacheNames = "store")
    public Optional<StoreDetails> getStore(final Integer storeId) {
        try {
            final var store = storeManagementApi.findStore(storeId);
            if (store.getStores() != null && !store.getStores().isEmpty()) {
                return Optional.of(store.getStores().get(0));
            }
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() != HttpStatus.NOT_FOUND) {
                throw e;
            }
        }
        return Optional.empty();
    }

    @Cacheable(cacheNames = "stores")
    public List<StoreDetails> getStores() {
        try {
            return storeManagementApi.getAllStores().getStores();

        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() != HttpStatus.NOT_FOUND) {
                throw e;
            }
        }
        return Collections.emptyList();
    }
}
