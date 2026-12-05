# Third-party notices

Provenance and license inventory for bundled assets and ported code
(plan Welle 1, item 11). This file records what ships in the app; it does
not grant any rights beyond the upstream licenses.

## Bundled fonts (`app/src/main/res/font/`)

All fonts are bundled locally; the app has no INTERNET permission and
downloads no font at runtime.

| Font | Files | License |
|---|---|---|
| Doto (variable) | `doto_variable.ttf`, `doto_family.xml` | SIL Open Font License 1.1 |
| Space Grotesk | `grotesk_regular.ttf`, `grotesk_medium.ttf`, `grotesk_family.xml` | SIL Open Font License 1.1 |
| Space Mono | `mono_regular.ttf`, `mono_bold.ttf`, `mono_family.xml` | SIL Open Font License 1.1 |

The previously bundled Poppins family (Fusion design island) was removed
in Welle 0 of the Bluetooth rep-counter plan and no longer ships.

## Ported sensor code

The rep-counting pipeline in `sensor-core` and the BLE transport in
`app/.../sensor/ble` were ported from the internal Fusion project
(`domain:sensor`, `data:sensor`) as project-internal code transfer by the
same authoring party. They are not third-party open-source components;
no external license terms apply. Algorithmic references inside the port
(e.g. Pan–Tompkins peak detection, DTW template matching) are cited in
the source comments of the respective files.

## Library dependencies

Runtime libraries (AndroidX, Room, Media3, Kyant Backdrop, Kotlin
coroutines) ship under their upstream licenses (predominantly
Apache License 2.0); see `gradle/libs.versions.toml` for the exact
artifact/version list. No license texts are redistributed beyond the
upstream artifacts themselves.
