# kstreamer

A from-scratch, **multi-protocol streaming SDK for Android** — built so the hard
parts (protocol parsing, demuxing, the playback pipeline) live in a **pure
Kotlin/JVM core that is fully unit-tested off-device**, while hardware decoding
and rendering live in a thin Android layer.

No FFmpeg, no ExoPlayer — this is a learning-grade-but-real implementation you can
read end to end. Protocol #1 is **HLS** (playlist → MPEG-TS demux → coded samples).

[![CI](https://github.com/tianwater-QAQ/kstreamer/actions/workflows/ci.yml/badge.svg)](https://github.com/tianwater-QAQ/kstreamer/actions/workflows/ci.yml)

## Why it's structured this way

Streaming code is notoriously hard to test because it usually tangles network I/O,
byte parsing and `MediaCodec` together. kstreamer cuts that knot:

- **`:core` — pure Kotlin/JVM.** Protocol abstraction, HLS playlist parsing, the
  MPEG-TS demuxer and the pull→demux→feed pipeline. Zero Android, zero real I/O
  (HTTP is an interface). Runs on any JVM and in CI. **This is where the logic — and
  the tests — live.**
- **`:android` — the device half.** A `MediaCodec` decoder + `Surface` renderer that
  *implements the core's `SampleSink`*, plus an `HttpURLConnection` data source.

The seam between them is one small interface (`SampleSink`), so the same pipeline
that's unit-tested on a laptop is what runs on a phone.

## Architecture

```
            ┌──────────────────────────  :core (pure Kotlin/JVM, tested)  ──────────────────────────┐
 URL ─────► │  StreamProtocol (pluggable: HLS today; RTMP/DASH next)                                 │
            │        │ open()                                                                         │
            │        ▼                                                                                │
            │  MediaSource ──► segments()                                                             │
            │        │                                                                                │
            │        ▼            HttpDataSource (interface)                                          │
            │  StreamPipeline ───────────────────────────►  pull segment bytes                       │
            │        │                                                                                │
            │        ▼                                                                                │
            │  Demuxer (MPEG-TS): PAT ─► PMT ─► PES ─► MediaSample{track, pts, bytes}                 │
            │        │                                                                                │
            └────────┼────────────────────────  SampleSink  ───────────────────────────────────────-┘
                     ▼
            ┌──────────────────────  :android (on device)  ──────────────────────┐
            │  MediaCodecVideoDecoder ──► hardware decode ──► Surface (render)    │
            └────────────────────────────────────────────────────────────────────┘
```

Adding a protocol = implement `StreamProtocol` + a `MediaSource` and
`ProtocolRegistry.register(...)`. Nothing downstream changes.

## What works today (0→1)

- **HLS**: master & media playlist parsing (variants, `EXTINF`, media sequence,
  `ENDLIST`, relative-URL resolution).
- **MPEG-TS demuxer**: PAT → PMT → PES, track discovery (H.264/H.265/AAC/MP3),
  per-PID PES reassembly, 33-bit PTS → microseconds.
- **Pipeline**: URL → segments → fetch → demux → `SampleSink`, end to end, covered
  by a test that drives a fake HTTP source through to decoded samples.
- **Android**: `MediaCodec` video decoder + `Surface` rendering skeleton.

```
$ ./gradlew :core:test     # 8 tests: HLS parser, TS demuxer, end-to-end pipeline
BUILD SUCCESSFUL
```

## Use it (Android)

```kotlin
val player = KStreamerPlayer()                 // HttpURLConnection by default
player.play("https://example.com/live/master.m3u8", surfaceView.holder.surface)
// ...
player.stop()
```

## Build & test

```bash
./gradlew :core:test          # pure-JVM core, no Android SDK needed
./gradlew :android:assemble   # needs the Android SDK (set ANDROID_HOME)
```

The Android module is only wired in when an Android SDK is present (see
`settings.gradle.kts`), so the core builds and tests anywhere.

## Roadmap

- [x] HLS playlists + MPEG-TS demux + pipeline (pure core, tested)
- [x] Android `MediaCodec` video decode → `Surface`
- [ ] Audio path: AAC/ADTS → `AudioTrack`, with A/V sync
- [ ] SPS/PPS parsing to drive correct `MediaFormat` (resolution, color)
- [ ] HLS live: playlist refresh, sliding window, discontinuities
- [ ] fMP4/CMAF segments (alongside MPEG-TS)
- [ ] **Protocol #2: RTMP** (handshake + chunk stream + AMF) behind the same `StreamProtocol`
- [ ] Adaptive bitrate switching
- [ ] Buffering/clock & a small player UI

Contributions welcome — see [CONTRIBUTING.md](CONTRIBUTING.md).

## License

[Apache License 2.0](LICENSE) © Tianwater
