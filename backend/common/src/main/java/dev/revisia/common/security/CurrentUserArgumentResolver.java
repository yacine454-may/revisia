package dev.revisia.common.security;

import dev.revisia.common.error.ApiException;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Remplit les paramètres {@link CurrentUser} des contrôleurs avec l'utilisateur du JWT vérifié par {@link ServiceSecurityFilter}. */
// [EXPLICATION] Remplit automatiquement les paramètres de type CurrentUser des contrôleurs REST.
// L'utilisateur a été rangé dans la requête par ServiceSecurityFilter ; s'il manque, erreur 401.
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType().equals(CurrentUser.class);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest request, WebDataBinderFactory binderFactory) {
        Object user = request.getAttribute(ServiceSecurityFilter.USER_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (user == null) throw ApiException.unauthorized("Authentification requise.");
        return user;
    }
}
