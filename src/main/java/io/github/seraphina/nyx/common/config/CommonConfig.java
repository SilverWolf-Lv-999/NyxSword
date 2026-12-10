package io.github.seraphina.nyx.common.config;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class CommonConfig {
    public static final Path CLIENT_PATH = FMLPaths.GAMEDIR.get().resolve("nyxclient");
    public static final Path CONFIG_PATH = CLIENT_PATH.resolve("config");
    public static final Path HUD_PATH = CLIENT_PATH.resolve("gui");
    public static final Path BACK_GROUND_PATH = HUD_PATH.resolve("background");
    public static final Path FRIEND = CLIENT_PATH.resolve("friend");

    public static final String BACKGROUND = BACK_GROUND_PATH.toString();

    public static void init() throws IOException {
        Files.createDirectories(CLIENT_PATH);
        Files.createDirectories(CONFIG_PATH);
        Files.createDirectories(HUD_PATH);
        Files.createDirectories(BACK_GROUND_PATH);
        Files.createDirectories(FRIEND);
    }
}