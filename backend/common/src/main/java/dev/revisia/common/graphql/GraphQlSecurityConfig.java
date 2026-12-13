package dev.revisia.common.graphql;

import dev.revisia.common.error.ApiException;
import dev.revisia.common.security.CurrentUser;
import dev.revisia.common.security.JwtVerifier;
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

// [EXPLICATION] Sécurité de GraphQL. Utilisée seulement par quiz-service et attempt-service, les deux
// services qui ont un /graphql.
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(WebGraphQlInterceptor.class)
/** Active seulement dans les services qui utilisent GraphQL (quiz-service, attempt-service). */
public class GraphQlSecurityConfig {

    /** Place l'utilisateur du JWT (vérifié ici, par le service lui-même) dans le contexte GraphQL. */
    @Bean
    // [EXPLICATION] Avant chaque requête GraphQL : lit le JWT et range l'utilisateur dans le contexte GraphQL
    // (clé "currentUser").
    // Les contrôleurs GraphQL le récupèrent avec @ContextValue CurrentUser currentUser.
    WebGraphQlInterceptor currentUserInterceptor(JwtVerifier jwt) {
        return (request, chain) -> {
            CurrentUser user = jwt.verify(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
            if (user != null) {
                request.configureExecutionInput((input, builder) ->
                        builder.graphQLContext(Map.of("currentUser", user)).build());
            }
            return chain.next(request);
        };
    }

    /** Traduit nos ApiException en erreurs GraphQL lisibles (message + catégorie). */
    @Bean
    // [EXPLICATION] Une ApiException lancée pendant une requête GraphQL devient une erreur GraphQL lisible
    // (champ "errors" de la réponse).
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
