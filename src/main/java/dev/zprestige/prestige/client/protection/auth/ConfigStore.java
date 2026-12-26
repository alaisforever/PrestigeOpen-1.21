package dev.zprestige.prestige.client.protection.auth;

import net.minecraft.client.MinecraftClient;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

public class ConfigStore {

    private static File dir() {
        File dir = new File(MinecraftClient.getInstance().runDirectory, "prestige" + File.separator + "configs");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    private static File autoSaveFile() {
        File base = new File(MinecraftClient.getInstance().runDirectory, "prestige");
        if (!base.exists()) {
            base.mkdirs();
        }
        return new File(base, "autosave.cfg");
    }

    private static String sanitize(String name) {
        return name.replaceAll("[^a-zA-Z0-9-_ ]", "_");
    }

    private static File findByName(String name) {
        File[] files = dir().listFiles((d, n) -> n.endsWith(".cfg"));
        if (files == null) {
            return null;
        }
        for (File f : files) {
            try {
                List<String> lines = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
                if (!lines.isEmpty() && lines.get(0).equals(name)) {
                    return f;
                }
            } catch (IOException ignored) {
            }
        }
        return null;
    }

    public static String list(String owner) {
        File[] files = dir().listFiles((d, n) -> n.endsWith(".cfg"));
        if (files == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (File f : files) {
            try {
                List<String> lines = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
                if (lines.size() < 3) {
                    continue;
                }
                sb.append(lines.get(0)).append(":").append(lines.get(1)).append(":").append(owner).append(":").append(lines.get(2)).append(";");
            } catch (IOException ignored) {
            }
        }
        return sb.toString();
    }

    public static String create(String name, String desc, String settings, int mode) {
        try {
            File f = findByName(name);
            if (f == null) {
                String base = sanitize(name);
                f = new File(dir(), base + ".cfg");
                int i = 1;
                while (f.exists()) {
                    f = new File(dir(), base + "_" + i + ".cfg");
                    i++;
                }
            }
            try (BufferedWriter w = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8))) {
                w.write(name);
                w.newLine();
                w.write(desc);
                w.newLine();
                w.write(String.valueOf(mode));
                w.newLine();
                w.write(settings);
            }
            return "Successfully created config.";
        } catch (IOException e) {
            return "Internal error whilst creating config.";
        }
    }

    public static String data(String name) {
        File f = findByName(name);
        if (f == null) {
            return "Invalid config.";
        }
        try {
            List<String> lines = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
            if (lines.size() < 4) {
                return "Invalid config.";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 3; i < lines.size(); i++) {
                sb.append(lines.get(i));
            }
            return sb.toString();
        } catch (IOException e) {
            return "Internal error whilst reading config.";
        }
    }

    public static String delete(String name) {
        File f = findByName(name);
        if (f != null && f.delete()) {
            return "Successfully deleted config.";
        }
        return "Config not found.";
    }

    public static void saveAutoSave(String settings) {
        try (BufferedWriter w = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(autoSaveFile()), StandardCharsets.UTF_8))) {
            w.write(settings);
        } catch (IOException ignored) {
        }
    }

    public static String loadAutoSave() {
        File f = autoSaveFile();
        if (!f.exists()) {
            return null;
        }
        try {
            StringBuilder sb = new StringBuilder();
            for (String line : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
                sb.append(line);
            }
            String s = sb.toString();
            return s.isEmpty() ? null : s;
        } catch (IOException e) {
            return null;
        }
    }
}
