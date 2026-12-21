<p align="center">
  <img src="./docs/analogy.svg" alt="" width="96" height="96">
</p>

<h1 align="center">Analogy</h1>

An Android app that makes phone use at home cost something. While connected to a
Home Network, apps are unusable unless there is Balance left, and the only way to get
more Balance is to physically walk to an NFC tag and scan it.

## Build and install

```sh
./gradlew testDebugUnitTest      # domain tests, no device needed
./gradlew installDebug           # build and push to a connected phone
```

Requires JDK 17 and Android SDK platform 36. `local.properties` points at the SDK.

## First run

Analogy cannot enforce anything until each step on the app's Setup screen is ticked:

1. **Enforcement service** — Accessibility → Analogy. On a sideloaded build Android blocks this
   behind a *restricted setting*; if the toggle is greyed out, open App info → ⋮ → **Allow
   restricted settings** first.
2. **Draw the Block Screen** — the overlay permission.
3. **Warn before it runs out** — notifications, for a single heads-up at five minutes left.
4. **Home Networks** — the network you are on is pre-ticked. Tick as many as you like (a holiday
   rental, a second home); Restriction runs on any of them. The nearby-networks list needs
   location permission *and* system location switched on.
5. **See the Wi-Fi name** — precise location permission *and* system location on. Without both,
   Android hides the name of the network you are on, and Restriction never starts at home.
6. **Tag** — hold the phone against the NTAG215. Pairing writes a secret and records the tag's
   factory UID; both must match on a later scan, so a copy on a spare tag is rejected.

Then put the tag somewhere you have to stand up to reach.

Note: **every `installDebug` switches the accessibility service back off** — that is Android's
behaviour for a reinstalled service, not a fault in the app. Re-enable it after each install.
`adb shell am force-stop dev.apoena.analogy` does the same, since the service lives in the app's
process and Android does not rebind it; relaunch the activity instead of force-stopping.

## Exercising the Block Screen

Waiting out a 30-minute Balance to test a change is impractical, so debug builds accept a
broadcast that spends it. It is compiled out of release builds.

```sh
adb shell am broadcast -a dev.apoena.analogy.DEBUG_SPEND -p dev.apoena.analogy
```

<!-- docs:start -->
## Documentation

- [CONTEXT.md](./CONTEXT.md) — the ubiquitous language: every term this project commits to using verbatim in code, tests and commits
- [docs/adr/0001-friction-not-enforcement.md](./docs/adr/0001-friction-not-enforcement.md) — why enforcement runs through an AccessibilityService rather than Device Owner, and which bypasses are accepted on purpose
<!-- docs:end -->
