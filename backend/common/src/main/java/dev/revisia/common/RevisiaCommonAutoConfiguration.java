package dev.revisia.common;

import dev.revisia.common.error.CommonExceptionHandler;
import dev.revisia.common.graphql.GraphQlSecurityConfig;
import dev.revisia.common.security.CurrentUserArgumentResolver;
import dev.revisia.common.storage.FileStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.util.List;

/** Activée automatiquement dans chaque service qui dépend de "common" (voir META-INF/spring/...imports). */
@AutoConfiguration
@Import({CommonExceptionHandler.class, GraphQlSecurityConfig.class})
public class RevisiaCommonAutoConfiguration implements WebMvcConfigurer {

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentUserArgumentResolver());
    }

    @Bean
    FileStorage fileStorage(@Value("${revisia.storage.root}") Path root) {
        return new FileStorage(root);
    }
}
