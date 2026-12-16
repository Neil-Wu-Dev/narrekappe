package com.narrekappe.backend.api.v1.endpoints;

import com.narrekappe.backend.mappers.PlatformMapper;
import com.narrekappe.backend.schemas.PlatformSchemas.*;
import com.narrekappe.backend.services.interfaces.ActorContextProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/session")
public class SessionEndpoint {
    public static final String COOKIE = "narrekappe_account";

    private final ActorContextProvider actors;
    private final PlatformMapper mapper;
    private final boolean secure;

    public SessionEndpoint(ActorContextProvider actors, PlatformMapper mapper,
                           @Value("${narrekappe.secure-cookie}") boolean secure) {
        this.actors = actors;
        this.mapper = mapper;
        this.secure = secure;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    Message register(@Valid @RequestBody Register body, HttpServletRequest request) {
        actors.register(body.name(), body.email(), body.role(), body.password(), request.getRemoteAddr());
        return new Message("Registration request received. Sign in with your email and password.");
    }

    @PostMapping("/login")
    ResponseEntity<Profile> login(@Valid @RequestBody Credentials body,
            @CookieValue(name = COOKIE, required = false) String token, HttpServletRequest request) {
        var session = actors.login(body.email(), body.password(), request.getRemoteAddr(), token);
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie(session.token(), session.lifetime()))
                .body(mapper.profile(session.account()));
    }

    @GetMapping
    Profile current(@CookieValue(name = COOKIE, required = false) String token) {
        return mapper.profile(actors.current(token));
    }

    @PatchMapping
    Profile rename(@CookieValue(name = COOKIE, required = false) String token, @Valid @RequestBody Name body) {
        return mapper.profile(actors.rename(token, body.name()));
    }

    @DeleteMapping
    ResponseEntity<Message> logout(@CookieValue(name = COOKIE, required = false) String token) {
        actors.logout(token);
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).body(new Message("Signed out."));
    }

    private String cookie(String token, Duration age) {
        return ResponseCookie.from(COOKIE, token).httpOnly(true).secure(secure)
                .sameSite("Strict").path("/api/v1").maxAge(age).build().toString();
    }
}
