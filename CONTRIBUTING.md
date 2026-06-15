# Contributing to kstreamer

Thanks for your interest! kstreamer is a from-scratch streaming SDK, so it's a
friendly place to learn how playlists, demuxers and `MediaCodec` actually fit
together.

## Ground rules

- **Keep the core pure.** Anything in `:core` must stay free of Android and real
  I/O (HTTP is the `HttpDataSource` interface). That's what keeps it testable.
- **Tests with logic.** New parsing/demuxing behaviour should come with a unit
  test in `:core` (`./gradlew :core:test`). The TS tests build real packets with
  `TsBuilder` — extend it rather than hard-coding hex.
- **Small, focused PRs.** One protocol feature / fix per PR.

## Dev setup

```bash
./gradlew :core:test          # no Android SDK needed
./gradlew :android:assemble   # needs ANDROID_HOME / a local.properties
```

## Adding a protocol

Implement `StreamProtocol` + a `MediaSource`, register it via
`ProtocolRegistry.register(...)`, and add tests against a fake `HttpDataSource`.
RTMP and DASH are the next ones on the roadmap — issues/PRs welcome.

By contributing you agree your contributions are licensed under the project's
[Apache 2.0 license](LICENSE).
