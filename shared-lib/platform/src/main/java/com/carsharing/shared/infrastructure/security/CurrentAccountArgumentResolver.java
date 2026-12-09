package com.carsharing.shared.infrastructure.security;

import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import com.carsharing.shared.security.CurrentUser;
import java.util.UUID;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Fills controller parameters from the access token: {@code @CurrentAccount UUID actor} gets the account id,
 * an {@link AuthenticatedUser} parameter gets the whole user (id, kind, email, name).
 */
public class CurrentAccountArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == AuthenticatedUser.class
                || (parameter.hasParameterAnnotation(CurrentAccount.class)
                && parameter.getParameterType() == UUID.class);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        AuthenticatedUser user = CurrentUser.require();
        return parameter.getParameterType() == UUID.class ? user.id() : user;
    }
}
