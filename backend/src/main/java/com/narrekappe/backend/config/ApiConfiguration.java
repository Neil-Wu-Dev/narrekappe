package com.narrekappe.backend.config;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.api.v1.WorkspaceContextResolver;
import com.narrekappe.backend.services.interfaces.ActorContextProvider;
import java.util.List;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import static com.narrekappe.backend.exceptions.PlatformException.Code.MODE_REQUIRED;

@Configuration(proxyBeanMethods = false)
class ApiConfiguration implements WebMvcConfigurer {
    private final ActorContextProvider accounts;

    ApiConfiguration(ActorContextProvider accounts) { this.accounts = accounts; }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new WorkspaceContextResolver(accounts));
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            private final Set<String> safeMethods = Set.of("GET", "HEAD", "OPTIONS");

            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                response.setHeader("Cache-Control", "no-store");
                if (!safeMethods.contains(request.getMethod()) && !"1".equals(request.getHeader("X-Narrekappe-Request"))) {
                    throw new PlatformException(MODE_REQUIRED, "This operation requires a same-origin application request.");
                }
                return true;
            }
        }).addPathPatterns("/api/v1/**");
    }
}

