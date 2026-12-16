package com.ssafy.bangboda.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
public class AiHttpClientConfig {

    @Bean
    RestClient.Builder aiRestClientBuilder() {
        return RestClient.builder();
    }
}
