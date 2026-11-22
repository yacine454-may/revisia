package dev.revisia.common.security;

import dev.revisia.common.error.ApiException;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/** Remplit les paramètres {@link CurrentUser} des contrôleurs à partir des en-têtes de la gateway. */
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    public static final String USER_ID = "X-User-Id";
    public static final String USER_ROLE = "X-User-Role";
    public static final String USER_NAME = "X-User-Name";

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType().equals(CurrentUser.class);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest request, WebDataBinderFactory binderFactory) {
        return fromHeaders(request.getHeader(USER_ID), request.getHeader(USER_ROLE), request.getHeader(USER_NAME));
    }

    /** Également utilisé par les contrôleurs GraphQL. */
    public static CurrentUser fromHeaders(String id, String role, String name) {
        if (id == null || role == null) {
            throw ApiException.unauthorized("Authentification requise.");
        }
        try {
            String decodedName = name == null ? "" : URLDecoder.decode(name, StandardCharsets.UTF_8);
            return new CurrentUser(Long.parseLong(id), role, decodedName);
        } catch (NumberFormatException e) {
            throw ApiException.unauthorized("Identité invalide.");
        }
    }
}
