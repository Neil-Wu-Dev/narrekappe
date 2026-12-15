package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.Account;
import java.time.Duration;

public interface ActorContextProvider {
    record Login(Account account, String token, Duration lifetime) {
        @Override public String toString() { return "Login[redacted]"; }
    }

    void register(String name, String email, Account.Role role, String password, String clientAddress);
    Login login(String email, String password, String clientAddress, String previousToken);
    Account current(String token);
    Account rename(String token, String name);
    void logout(String token);

}
