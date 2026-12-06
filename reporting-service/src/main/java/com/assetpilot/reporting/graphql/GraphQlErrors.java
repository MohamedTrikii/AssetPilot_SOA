package com.assetpilot.reporting.graphql;

import com.assetpilot.reporting.rebuild.ProjectionRebuilder.RebuildException;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.stereotype.Component;

/** Une reconstruction impossible (journal injoignable, déjà en cours) devient une erreur GraphQL lisible. */
@Component
public class GraphQlErrors extends DataFetcherExceptionResolverAdapter {

    @Override
    protected GraphQLError resolveToSingleError(Throwable ex, DataFetchingEnvironment env) {
        if (ex instanceof RebuildException) {
            return GraphqlErrorBuilder.newError(env)
                    .errorType(ErrorType.INTERNAL_ERROR)
                    .message(ex.getMessage())
                    .build();
        }
        return null;
    }
}
