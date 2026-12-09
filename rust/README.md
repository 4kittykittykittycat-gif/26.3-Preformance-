# rust: the Rust build

[Horizon](https://github.com/horizon-rust/horizon), the game rewritten in Rust, through the browser
port in [horizon-web](https://github.com/nobuildersnotools/horizon-web) (ADR 0068). It draws with
WebGPU, and `rust.html` opens it.

It's built as Horizon makes it, with no mods. The only change is the title screen's bottom-left
line, which says **made by maz_35** in place of Horizon's version (`Horizon.titleLine` in
`tools/build`). The tab is titled "Chromium Rust 26.3".

Horizon itself is never committed: `chromium.properties` pins a commit, and `./chromium setup` clones it
into `work/horizon`.

## Build

```sh
./chromium build --only rust     # into app-web/build/rust/
./gradlew :app-web:serve       # then open http://localhost:8080/rust.html
```

It needs Rust (nightly, as Horizon's `web/build.sh` names), wasm-bindgen, binaryen's `wasm-opt` and
Python 3; `./chromium build` says what's missing.

| In `work/` | What |
| --- | --- |
| `horizon/` | The pinned Horizon commit |
| `horizon-stage/` | A copy of it with the title edit, where `web/package.py` runs (unchanged files keep their times, so rebuilds are incremental) |
| `horizon-resources/<version>/` | Horizon's resources, prepared from the game's files once |
| `horizon-target/` | Cargo's output |
