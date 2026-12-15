package com.narrekappe.backend.services;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.models.Account;
import com.narrekappe.backend.models.Workspace;
import com.narrekappe.backend.repositories.interfaces.IdentityRepository;
import com.narrekappe.backend.services.interfaces.ActorContextProvider;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionOperations;
import static com.narrekappe.backend.exceptions.PlatformException.Code.*;

public class Authentication implements ActorContextProvider {
    private static final Duration LIFETIME = Duration.ofHours(8);
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private final IdentityRepository identity;
    private final PasswordEncoder passwords;
    private final TransactionOperations transactions;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;

    public Authentication(IdentityRepository identity, PasswordEncoder passwords, TransactionOperations transactions) {
        this.identity = identity;
        this.passwords = passwords;
        this.transactions = transactions;
        dummyHash = passwords.encode(newToken());
    }

    @Override public void register(String name, String email, Account.Role role, String password, String clientAddress) {
        throttle("register:" + clientAddress, 30);
        var account = Account.register(name, email, role, password);
        var hash = passwords.encode(password);
        transactions.executeWithoutResult(status -> {
            if (identity.register(account, hash) && role == Account.Role.ADMIN) {
                identity.saveWorkspace(Workspace.initialize(account));
            }
        });
    }

    @Override public Login login(String email, String password, String clientAddress, String previousToken) {
        var key = Account.emailKey(email);
        throttle("login-address:" + clientAddress, 120);
        throttle("login-identity:" + key, 12);
        var credential = identity.credential(key);
        boolean valid = passwords.matches(password, credential.map(IdentityRepository.Credential::hash).orElse(dummyHash));
        if (!valid || credential.isEmpty()) throw new PlatformException(INVALID_CREDENTIALS, "Email or password is incorrect.");
        var account = credential.orElseThrow().account();
        var token = newToken();
        transactions.executeWithoutResult(status -> {
            logout(previousToken);
            identity.openSession(digest(token), account.id(), Instant.now().plus(LIFETIME));
        });
        return new Login(account, token, LIFETIME);
    }

    @Override public Account current(String token) {
        if (validToken(token)) {
            var account = identity.authenticated(digest(token), Instant.now());
            if (account.isPresent()) return account.orElseThrow();
        }
        throw new PlatformException(SESSION_REQUIRED, "Sign in to use this feature.");
    }

    @Override public Account rename(String token, String name) {
        return identity.saveName(current(token).rename(name));
    }

    @Override public void logout(String token) {
        if (validToken(token)) identity.closeSession(digest(token));
    }

    @Scheduled(fixedDelay = 900_000)
    public void purgeExpired() {
        identity.purgeExpired(Instant.now());
    }

    private void throttle(String key, int limit) {
        var now = Instant.now();
        if (identity.consume(digest(key), now, now.plus(WINDOW), limit) > limit) {
            throw new PlatformException(TOO_MANY_REQUESTS, "Too many requests. Try again in a few minutes.");
        }
    }

    private String newToken() {
        var bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static boolean validToken(String value) {
        return value != null && value.matches("[A-Za-z0-9_-]{43}");
    }

    private static String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime.", ex);
        }
    }
}
