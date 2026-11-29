package com.assetpilot.notification.grpc;

import io.micrometer.core.instrument.binder.grpc.ObservationGrpcServerInterceptor;
import io.micrometer.observation.ObservationRegistry;
import net.devh.boot.grpc.server.interceptor.GrpcGlobalServerInterceptor;
import org.springframework.context.annotation.Configuration;

/**
 * Traçage distribué (US-043) : le starter gRPC n'instrumente pas les appels. L'intercepteur
 * Micrometer crée un span par RPC et transmet le contexte de trace dans les métadonnées gRPC.
 */
@Configuration(proxyBeanMethods = false)
public class GrpcObservationConfig {

    @GrpcGlobalServerInterceptor
    ObservationGrpcServerInterceptor observationGrpcServerInterceptor(ObservationRegistry observationRegistry) {
        return new ObservationGrpcServerInterceptor(observationRegistry);
    }
}
