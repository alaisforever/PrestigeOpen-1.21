# PrestigeOpen-1.21

Source for a Minecraft **1.21** Fabric client. Categories: Combat, Misc, Movement, Visual, Menu and Configs.

## Build

Requires **JDK 21**.

Windows:
```bat
gradlew.bat clean build
```

Linux/macOS:
```sh
./gradlew clean build
```

The mod JAR is generated in `build/libs/`. Install it alongside Fabric Loader and Fabric API for Minecraft 1.21. Open the interface with **Right Shift**.

## Features

Anchor Macro, Safe Anchor, Auto Shield Breaker, Auto Totem, Auto Elytra, Auto Mace, Panic with Detect Players, and Original/Retro Click GUI.

Anchor Macro includes Silent Aim, Aim FOV and **MinePVP Bypass**. The latter defaults off and selects server confirmations instead of the faster predicted sequence when enabled.

## Fresh configuration

No saved module configuration, keybindings, player lists, selected targets, accounts, sessions, worlds, recordings or runtime logs are distributed. Runtime files are created locally when the client is launched. No local backup JARs or absolute machine paths are required to build.

The source history uses a generic project identity. Public repository ownership remains visible on GitHub.

## Credits

Based on Prestige by zPrestige, with adaptations from OpenPrestige and Hero's Anchor Optimizer. Some source was reconstructed from an existing 1.21 binary. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for credits and retained third-party license notices.

## Motivation

Why? I bought Prestige a few months ago, and it’s been going downhill little by little. It’s not worth buying now, so I wanted to do this to keep people from wasting their money on that shi
