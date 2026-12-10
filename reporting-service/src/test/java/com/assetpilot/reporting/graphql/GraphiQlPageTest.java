package com.assetpilot.reporting.graphql;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * La page /graphiql est lue par Spring Boot sur le classpath (graphiql/index.html) : la nôtre doit masquer
 * celle de Spring for GraphQL, qui charge graphiql sur unpkg sans version et ne s'affiche plus depuis graphiql 6.
 */
class GraphiQlPageTest {

    private static final Pattern UNPKG = Pattern.compile("https://unpkg\\.com/((?:@[^/]+/)?[^/@\"]+)(@[^/\"]+)?/");

    @Test
    void laPageDuServiceMasqueCelleDeSpringEtFigeLesVersions() throws IOException {
        String html = new ClassPathResource("graphiql/index.html").getContentAsString(StandardCharsets.UTF_8);

        assertThat(html).contains("AssetPilot Reporting");
        Matcher url = UNPKG.matcher(html);
        int count = 0;
        while (url.find()) {
            count++;
            assertThat(url.group(2)).as("version figée pour %s", url.group(1)).matches("@\\d+\\.\\d+\\.\\d+");
        }
        assertThat(count).isEqualTo(6);
    }
}
