package kz.narxoz.carrental.config;

import java.time.Clock;
import java.time.ZoneId;
import kz.narxoz.carrental.domain.PriceCalculator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Almaty"));
    }

    @Bean
    public PriceCalculator priceCalculator() {
        return new PriceCalculator();
    }
}
