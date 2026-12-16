package com.narrekappe.backend.api.v1;

import com.narrekappe.backend.api.v1.endpoints.SessionEndpoint;
import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.models.Workspace;
import com.narrekappe.backend.services.interfaces.ActorContextProvider;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.util.WebUtils;
import static com.narrekappe.backend.exceptions.PlatformException.Code.INVALID_INPUT;

public final class WorkspaceContextResolver implements HandlerMethodArgumentResolver {
    private final ActorContextProvider accounts;

    public WorkspaceContextResolver(ActorContextProvider accounts) { this.accounts = accounts; }

    @Override public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == Workspace.Context.class;
    }

    @Override public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mav,
            NativeWebRequest request, WebDataBinderFactory binder) {
        var http = request.getNativeRequest(HttpServletRequest.class);
        var cookie = WebUtils.getCookie(http, SessionEndpoint.COOKIE);
        var account = accounts.current(cookie == null ? null : cookie.getValue());
        var header = request.getHeader("X-Workspace-Id");
        if (header != null) {
            try {
                return new Workspace.Context(account, UUID.fromString(header));
            } catch (IllegalArgumentException ignored) {
                // Report the same input error for a malformed or missing selection.
            }
        }
        throw new PlatformException(INVALID_INPUT, "Select a learning space first.");
    }
}
