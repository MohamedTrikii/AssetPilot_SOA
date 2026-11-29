package com.assetpilot.asset_service.config;

import io.micrometer.core.instrument.binder.grpc.ObservationGrpcClientInterceptor;
import io.micrometer.observation.ObservationRegistry;
import net.devh.boot.grpc.client.interceptor.GrpcGlobalClientInterceptor;
import org.springframework.context.annotation.Configuration;

/**
 * Traçage distribué (US-043) : le starter gRPC n'instrumente pas les appels. L'intercepteur
 * Micrometer crée un span par RPC et transmet le contexte de trace dans les métadonnées gRPC.
 */
@Configuration(proxyBeanMethods = false)
public class GrpcObservationConfig {

    @GrpcGlobalClientInterceptor
    ObservationGrpcClientInterceptor observationGrpcClientInterceptor(ObservationRegistry observationRegistry) {
        return new ObservationGrpcClientInterceptor(observationRegistry);
    }
}
