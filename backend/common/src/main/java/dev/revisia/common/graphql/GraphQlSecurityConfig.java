package dev.revisia.common.graphql;

import dev.revisia.common.error.ApiException;
import dev.revisia.common.security.CurrentUserArgumentResolver;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.graphql.server.WebGraphQlInterceptor;
import org.springframework.http.HttpHeaders;

import java.util.Map;

@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(WebGraphQlInterceptor.class)
/** Active seulement dans les services qui utilisent GraphQL (quiz-service, attempt-service). */
public class GraphQlSecurityConfig {

    /** Place l'utilisateur courant (en-têtes X-User-* de la gateway) dans le contexte GraphQL. */
    @Bean
    WebGraphQlInterceptor currentUserInterceptor() {
        return (request, chain) -> {
            HttpHeaders h = request.getHeaders();
            String id = h.getFirst(CurrentUserArgumentResolver.USER_ID);
            if (id != null) {
                var user = CurrentUserArgumentResolver.fromHeaders(id,
                        h.getFirst(CurrentUserArgumentResolver.USER_ROLE), h.getFirst(CurrentUserArgumentResolver.USER_NAME));
                request.configureExecutionInput((input, builder) ->
                        builder.graphQLContext(Map.of("currentUser", user)).build());
            }
            return chain.next(request);
        };
    }

    /** Traduit nos ApiException en erreurs GraphQL lisibles (message + catégorie). */
    @Bean
    DataFetcherExceptionResolverAdapter apiExceptionResolver() {
        return new DataFetcherExceptionResolverAdapter() {
            @Override
            protected GraphQLError resolveToSingleError(Throwable ex, DataFetchingEnvironment env) {
                if (!(ex instanceof ApiException api)) return null;
                ErrorType type = switch (api.status()) {
                    case NOT_FOUND -> ErrorType.NOT_FOUND;
                    case FORBIDDEN -> ErrorType.FORBIDDEN;
                    case UNAUTHORIZED -> ErrorType.UNAUTHORIZED;
                    default -> ErrorType.BAD_REQUEST;
                };
                return GraphqlErrorBuilder.newError(env).errorType(type).message(api.getMessage()).build();
            }
        };
    }
}
