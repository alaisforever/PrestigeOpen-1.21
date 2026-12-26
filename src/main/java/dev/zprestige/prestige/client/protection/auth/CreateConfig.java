package dev.zprestige.prestige.client.protection.auth;

public class CreateConfig {

    public static String run(String name, String description, String settings, int mode) {
        return ConfigStore.create(name, description, settings, mode);
    }
}
