package com.assetpilot.reporting.graphql;

import graphql.GraphQLContext;
import graphql.execution.CoercedVariables;
import graphql.language.StringValue;
import graphql.language.Value;
import graphql.schema.Coercing;
import graphql.schema.CoercingParseLiteralException;
import graphql.schema.CoercingParseValueException;
import graphql.schema.GraphQLScalarType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.execution.RuntimeWiringConfigurer;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.function.Function;

/** Scalaires DateTime (Instant UTC) et Date (jour), sérialisés en ISO-8601. */
@Configuration
public class ScalarConfig {

    @Bean
    RuntimeWiringConfigurer scalars() {
        return wiring -> wiring
                .scalar(iso("DateTime", Instant.class, Instant::parse))
                .scalar(iso("Date", LocalDate.class, LocalDate::parse));
    }

    private static <T> GraphQLScalarType iso(String name, Class<T> type, Function<String, T> parser) {
        return GraphQLScalarType.newScalar().name(name).description(name + " ISO-8601").coercing(new Coercing<T, String>() {
            @Override
            public String serialize(Object value, GraphQLContext context, Locale locale) {
                return value.toString();
            }

            @Override
            public T parseValue(Object input, GraphQLContext context, Locale locale) {
                try {
                    return parser.apply(input.toString());
                } catch (RuntimeException e) {
                    throw new CoercingParseValueException("Valeur " + name + " invalide : " + input);
                }
            }

            @Override
            public T parseLiteral(Value<?> input, CoercedVariables variables, GraphQLContext context, Locale locale) {
                if (input instanceof StringValue s) {
                    try {
                        return parser.apply(s.getValue());
                    } catch (RuntimeException e) {
                        throw new CoercingParseLiteralException("Valeur " + name + " invalide : " + s.getValue());
                    }
                }
                throw new CoercingParseLiteralException(name + " attendu sous forme de chaîne");
            }
        }).build();
    }
}
