# Gamma Utility

Minecraft 1.21.11 Fabric client mod. Java 21, Yarn 1.21.11+build.3, Fabric Loader 0.18.1, Fabric API 0.141.7+1.21.11.

## Features in this test build
- **Gamma Utility** is the registered G keybind and appears by that exact name in Minecraft Controls, where its key can be changed.
- Right Alt (AltGr) opens the Custom Macro Builder and is intentionally not registered in Controls.
- Configure a keyboard trigger, keyboard actions, left/right mouse actions, and fixed/random tick delays.
- Settings save to `config/gammautility-macro.properties`.
- The old B macro and Auto Totem feature are not included.

## Build
Run `gradle clean build` with Gradle installed and Java 21. The jar will be in `build/libs/`.

## Icon
Put the existing Gamma Utility icon image at `src/main/resources/assets/gammautility/icon.png`. This source bundle did not contain the previous icon, so it could not be copied into this project.

Note: this project has not been compiled in the user's exact environment. Also test macro input behavior in a local single-player world before relying on it; synthetic input handling can vary by Minecraft/Fabric mappings.
