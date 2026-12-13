# Rawler ImageIO

This Gradle subproject provides an ImageIO reader backed by the Rawler crate in
the `lightcrafts/coprocesses/dnglab` submodule. It builds and bundles the
platform-native `lzrawler` library and calls it through Java's Foreign Function
& Memory API; it does not launch the `dnglab` executable.

The module requires Java 25 and Rust 1.89 or newer. Initialize the submodules
and build the library with:

```shell
git submodule update --init --recursive
./gradlew :rawler-imageio:build
```

The Canon EOS R6 Mark III integration test reads `/tmp/Canon_EOS_R6_Mark_III.CR3`
when that file is present; it is skipped when the fixture is unavailable. Run it
by itself, or supply another RAW fixture path:

```shell
./gradlew :rawler-imageio:test --tests org.lightzone.rawler.imageio.RawlerImageReaderSpiTest.readsCanonEosR6MarkIiiCr3WhenFixtureIsAvailable
./gradlew :rawler-imageio:test --tests org.lightzone.rawler.imageio.RawlerImageReaderSpiTest.readsCanonEosR6MarkIiiCr3WhenFixtureIsAvailable -Drawler.test.raw=/path/to/image.CR3
```

The test writes `<input-name>_developed.png` and `<input-name>_bayer.png` next
to the input RAW file. The Bayer PNG preserves the single-band 16-bit samples.

The reader is registered with ImageIO automatically. `ImageIO.read()` returns
the Rawler-developed RGB image. Applications that need sensor data before
demosaicing can obtain a `RawlerImageReader` from ImageIO and call
`readRaw(0)`. The returned `RawImage` contains a single-band unsigned
16-bit image, the CFA pattern and dimensions, sample bit depth, black/white
levels, and the active sensor area when Rawler provides it. `getRawMetadata()`
provides camera information and dimensions, and the reader exposes embedded
preview and thumbnail images through `readPreview()` and ImageIO's thumbnail
methods.

Applications that need demosaiced linear data can call `readLinearRgb16(0)`.
It returns interleaved unsigned 16-bit samples in linear ProPhoto RGB, with
camera calibration and white balance applied, but without tone curves or
transfer encoding. Interpret each Java `short` sample as unsigned using
`sample & 0xffff`. LightZone's Rawler decoder wraps these samples in its
matching linear ProPhoto color model. `readRaw(0)` remains available for Bayer
sensor data.

```java
try (ImageInputStream input = ImageIO.createImageInputStream(rawFile)) {
    final Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
    final RawlerImageReader reader = (RawlerImageReader) readers.next();
    try {
        reader.setInput(input);
        BufferedImage developed = reader.read(0);
        RawBayerImage sensor = reader.readRaw(0);
    } finally {
        reader.dispose();
    }
}
```

The native Rawler API currently consumes a path, so ImageInputStream data is
copied to a temporary file while the reader is open. The reader owns and
removes that temporary file on reset or disposal; the caller retains ownership
of the ImageInputStream. The JVM must permit FFM native access, for example
with `--enable-native-access=ALL-UNNAMED` when using the class path.
The jar contains the native library for the platform on which that jar was
built; produce a separate jar on each target OS/architecture.

The existing LightZone RAW decoder selection is intentionally not changed by
this module.
