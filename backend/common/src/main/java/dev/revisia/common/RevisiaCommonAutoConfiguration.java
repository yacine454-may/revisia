package dev.revisia.common;

import dev.revisia.common.error.CommonExceptionHandler;
import dev.revisia.common.graphql.GraphQlSecurityConfig;
import dev.revisia.common.security.CurrentUserArgumentResolver;
import dev.revisia.common.security.JwtVerifier;
import dev.revisia.common.security.ServiceSecurityFilter;
import dev.revisia.common.storage.FileStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.util.List;

/** Activée automatiquement dans chaque service qui dépend de "common" (voir META-INF/spring/...imports). */
// [EXPLICATION] MODULE common = du code PARTAGÉ par tous les microservices métier (user, course, quiz, ai,
// attempt).
// Ce n'est pas un service : c'est une bibliothèque (un .jar) ajoutée comme dépendance dans leur pom.xml.
// Cette classe est chargée AUTOMATIQUEMENT au démarrage de chaque service et crée les objets communs :
// le vérificateur de JWT, le filtre de sécurité, le stockage de fichiers et la gestion des erreurs.
@AutoConfiguration
@Import({CommonExceptionHandler.class, GraphQlSecurityConfig.class})
public class RevisiaCommonAutoConfiguration implements WebMvcConfigurer {

    @Override
    // [EXPLICATION] Permet d'écrire « CurrentUser user » en paramètre d'un contrôleur : Spring le remplit
    // avec l'utilisateur du JWT.
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentUserArgumentResolver());
    }

    @Bean
    // [EXPLICATION] Crée le vérificateur de JWT avec le secret lu dans la configuration (config-
    // repo/application.yml, revisia.jwt.secret).
    JwtVerifier jwtVerifier(@Value("${revisia.jwt.secret}") String secret) {
        return new JwtVerifier(secret);
    }

    /** Filtre de sécurité du service : JWT pour /api/**, secret interne pour /internal/**. */
    @Bean
    // [EXPLICATION] Installe le filtre de sécurité : il s'exécute AVANT chaque contrôleur du service.
    FilterRegistrationBean<ServiceSecurityFilter> serviceSecurityFilter(JwtVerifier jwt,
                                                                         @Value("${revisia.internal.secret}") String internalSecret) {
        FilterRegistrationBean<ServiceSecurityFilter> registration =
                new FilterRegistrationBean<>(new ServiceSecurityFilter(jwt, internalSecret));
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }

    @Bean
    // [EXPLICATION] Dossier où sont rangés les PDF et les images déposés (revisia.storage.root).
    FileStorage fileStorage(@Value("${revisia.storage.root}") Path root) {
        return new FileStorage(root);
    }
}
