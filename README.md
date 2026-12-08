# Cosmic Render Compat

Forge 1.20.1 patch mod that makes Cosmic Horizons work with Oculus shader packs, Embeddium and Voxy.
Cosmic keeps the sky, atmosphere, sun, moon, planets and space; the shader pack does lighting, shadows,
water, clouds, colour and bloom.

Fixes inside Cosmic itself live on the `render-compat` branch of the Cosmic Horizons fork.

Build: `gradlew build` (JDK 17). Put the compile-only jars in `libs/` (names in `gradle.properties`),
or set their paths in your own `~/.gradle/gradle.properties`.

License: CC BY-NC-SA 4.0, same as Cosmic Horizons.
