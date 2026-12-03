package com.assetpilot.audit.grpc;

import io.micrometer.core.instrument.binder.grpc.ObservationGrpcServerInterceptor;
import io.micrometer.observation.ObservationRegistry;
import net.devh.boot.grpc.server.interceptor.GrpcGlobalServerInterceptor;
import org.springframework.context.annotation.Configuration;

/** Traçage distribué (US-043) : un span par appel gRPC, contexte de trace lu dans les métadonnées. */
@Configuration(proxyBeanMethods = false)
public class GrpcObservationConfig {

    @GrpcGlobalServerInterceptor
    ObservationGrpcServerInterceptor observationGrpcServerInterceptor(ObservationRegistry observationRegistry) {
        return new ObservationGrpcServerInterceptor(observationRegistry);
    }
}
