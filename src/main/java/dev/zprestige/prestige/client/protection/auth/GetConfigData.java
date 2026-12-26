package dev.zprestige.prestige.client.protection.auth;

public class GetConfigData {

    public static String run(String name) {
        return ConfigStore.data(name);
    }
}
