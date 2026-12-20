package com.architecture.capstone.infrastructure.config;

import com.architecture.capstone.application.AssetApplicationService;
import com.architecture.capstone.domain.port.out.AssetRepositoryPort;
import com.architecture.capstone.domain.port.out.DomainEventPublisherPort;
import com.architecture.capstone.domain.port.out.MalwareScannerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the plain-Java use-case service to its adapters (the core never sees Spring). */
@Configuration
public class BeanConfig {

    @Bean
    public AssetApplicationService assetApplicationService(AssetRepositoryPort repository,
                                                           DomainEventPublisherPort events,
                                                           MalwareScannerPort scanner) {
        return new AssetApplicationService(repository, events, scanner);
    }
}
