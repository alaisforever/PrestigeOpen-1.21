package dev.zprestige.prestige.client.protection.auth;

public class DeleteConfig {

    public static String run(String name) {
        return ConfigStore.delete(name);
    }
}
