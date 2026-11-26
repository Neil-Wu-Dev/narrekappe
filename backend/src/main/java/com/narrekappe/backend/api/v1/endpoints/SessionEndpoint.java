package com.narrekappe.backend.api.v1.endpoints;

import com.narrekappe.backend.mappers.PlatformMapper;
import com.narrekappe.backend.schemas.PlatformSchemas.*;
import com.narrekappe.backend.services.interfaces.ActorContextProvider;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/session")
public class SessionEndpoint {
    static final String COOKIE = "narrekappe_session";

    private final ActorContextProvider actors;
    private final PlatformMapper mapper;
    private final boolean secure;

    public SessionEndpoint(ActorContextProvider actors, PlatformMapper mapper,
                           @Value("${narrekappe.secure-cookie}") boolean secure) {
        this.actors = actors;
        this.mapper = mapper;
        this.secure = secure;
    }

    @GetMapping
    Session current(@CookieValue(name = COOKIE, required = false) UUID cookie) {
        return mapper.session(actors.current(cookie));
    }

    @PostMapping
    ResponseEntity<Session> select(@CookieValue(name = COOKIE, required = false) UUID cookie,
                                   @Valid @RequestBody SelectMode request) {
        var session = actors.select(cookie, request.mode());
        var setCookie = ResponseCookie.from(COOKIE, session.id().toString()).httpOnly(true)
                .secure(secure).sameSite("Lax").path("/api/v1").maxAge(Duration.ofDays(180)).build();
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, setCookie.toString()).body(mapper.session(session));
    }
}

