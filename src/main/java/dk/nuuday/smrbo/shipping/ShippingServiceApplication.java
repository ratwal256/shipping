package dk.nuuday.smrbo.shipping;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@ConfigurationPropertiesScan({"dk.nuuday.smrbo"})
@SpringBootApplication(scanBasePackages = "dk.nuuday.smrbo")
@EnableJpaRepositories
@EnableScheduling
public class ShippingServiceApplication {

    @Bean("callbackSenderPool")
    public ThreadPoolTaskExecutor callbackSenderPool() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(Integer.MAX_VALUE);
        executor.setThreadNamePrefix("CallbackSender-");
        executor.initialize();
        return executor;
    }

    public static void main(String[] args) {
        SpringApplication.run(ShippingServiceApplication.class, args);
    }
}
