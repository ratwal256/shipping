package dk.nuuday.smrbo.shipping.config;

import dk.nuuday.smrbo.iris.IrisOrderApi;
import dk.nuuday.smrbo.postnord.PostNordApi;
import dk.nuuday.smrbo.stock.AutomaticReplenishmentApi;
import dk.nuuday.smrbo.stock.ItemApi;
import dk.nuuday.smrbo.stock.StockApi;
import dk.nuuday.smrbo.stock.StockManagementApi;
import dk.nuuday.smrbo.store.StoreManagementApi;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.client.RestTemplate;

@Configuration
@RequiredArgsConstructor
public class RestClientsConfiguration {
    @Value("${iris.endpoint:http://smrbo-iris-service:8080}")
    private String irisEndpoint;

    @Value("${store.endpoint:http://smrbo-store-service:8080}")
    private String storeEndpoint;

    @Value("${stock.endpoint:http://smrbo-stock-service:8080}")
    private String stockEndpoint;

    @Value("${postnord.endpoint:http://smrbo-postnord-service:8080}")
    private String postNordEndpoint;

    private final RestTemplate restTemplate;

    @Bean
    @Primary
    public IrisOrderApi irisOrderApi() {
        return new IrisOrderApi(irisApiClient());
    }

    @Bean
    @Primary
    public StoreManagementApi storeApi() {
        return new StoreManagementApi(storeApiClient());
    }

    @Bean
    @Primary
    public AutomaticReplenishmentApi automaticReplenishmentApi() {
        return new AutomaticReplenishmentApi(stockApiClient());
    }

    @Bean
    @Primary
    public StockApi stockApi() {
        return new StockApi(stockApiClient());
    }

    @Bean
    @Primary
    public StockManagementApi stockManagementApi() {
        return new StockManagementApi(stockApiClient());
    }

    @Bean
    @Primary
    public ItemApi itemApi() {
        return new ItemApi(stockApiClient());
    }

    @Bean
    @Primary
    public PostNordApi postNordApi() {
        return new PostNordApi(postNordApiClient());
    }

    @Bean(name = "dk.nuuday.smrbo.iris.ApiClient")
    public dk.nuuday.smrbo.iris.ApiClient irisApiClient() {
        final dk.nuuday.smrbo.iris.ApiClient apiClient = new dk.nuuday.smrbo.iris.ApiClient(restTemplate);
        apiClient.setBasePath(irisEndpoint);
        return apiClient;
    }

    @Bean(name = "dk.nuuday.smrbo.store.ApiClient")
    public dk.nuuday.smrbo.store.ApiClient storeApiClient() {
        final dk.nuuday.smrbo.store.ApiClient apiClient = new dk.nuuday.smrbo.store.ApiClient(restTemplate);
        apiClient.setBasePath(storeEndpoint);
        return apiClient;
    }

    @Bean(name = "dk.nuuday.smrbo.stock.ApiClient")
    public dk.nuuday.smrbo.stock.ApiClient stockApiClient() {
        final dk.nuuday.smrbo.stock.ApiClient apiClient = new dk.nuuday.smrbo.stock.ApiClient(restTemplate);
        apiClient.setBasePath(stockEndpoint);
        return apiClient;
    }

    @Bean(name = "dk.nuuday.smrbo.postnord.ApiClient")
    public dk.nuuday.smrbo.postnord.ApiClient postNordApiClient() {
        final dk.nuuday.smrbo.postnord.ApiClient apiClient = new dk.nuuday.smrbo.postnord.ApiClient(restTemplate);
        apiClient.setBasePath(postNordEndpoint);
        return apiClient;
    }
}
