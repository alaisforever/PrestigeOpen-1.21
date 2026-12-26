package dev.zprestige.prestige.client.protection.auth;

import dev.zprestige.prestige.client.Prestige;

public class GetConfig {

    public static String run() {
        String owner = Prestige.Companion.getSession() != null ? Prestige.Companion.getSession().getUsername() : "User";
        return ConfigStore.list(owner);
    }
}
