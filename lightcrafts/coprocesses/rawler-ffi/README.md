# Rawler FFM bridge

This crate exposes the `dnglab/rawler` decoder through a small C ABI consumed
by LightZone's Java Foreign Function & Memory API wrapper. The Gradle
`:lightcrafts:jni` task builds the platform-native library and stages it with
the other application libraries. Building requires Rust 1.89 or newer and the
`lightcrafts/coprocesses/dnglab` submodule.
