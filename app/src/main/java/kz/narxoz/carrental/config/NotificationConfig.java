package kz.narxoz.carrental.config;

import kz.narxoz.carrental.client.DownstreamProperties;
import kz.narxoz.carrental.client.HttpNotificationClient;
import kz.narxoz.carrental.domain.NotificationPort;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(DownstreamProperties.class)
public class NotificationConfig {

    @Bean
    public RestClient downstreamRestClient(RestClient.Builder builder, DownstreamProperties downstream) {
        return HttpNotificationClient.restClient(builder, downstream);
    }

    @Bean
    public NotificationPort notificationPort(RestClient downstreamRestClient) {
        return new HttpNotificationClient(downstreamRestClient);
    }
}
