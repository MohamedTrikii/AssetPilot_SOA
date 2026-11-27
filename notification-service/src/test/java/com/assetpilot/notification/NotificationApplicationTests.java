package com.assetpilot.notification;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {"grpc.server.port=0", "server.port=0"})
class NotificationApplicationTests {

    @Test
    void contextLoads() {
    }
}
