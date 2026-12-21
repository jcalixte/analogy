# Analogy

An Android app that makes phone use at home cost something. While connected to the
a Home Network, apps are unusable unless there is Balance left, and the only way to
get more Balance is to physically walk to an NFC tag and scan it.

## Language

### Place and state

**Home Network**:
A wifi SSID the user designates as home. There can be several: a second home or a holiday rental is one more Home Network. Identified by name only, never by access point, so mesh handover and band switching do not deactivate Restriction.
_Avoid_: home wifi, my network, home AP

**Restriction**:
The state, active only while joined to a Home Network, in which Blocked Apps require Balance.
_Avoid_: lockdown, focus mode, blocking mode

### Time

**Balance**:
The number of minutes of Blocked App use remaining.
_Avoid_: quota, budget, credit, allowance, timer

**Grant**:
Setting the Balance to the Grant Size. Never additive — a Grant at 25 minutes remaining yields the Grant Size, not 25 plus it.
_Avoid_: top-up, refill, reward, adding time

**Grant Size**:
The configurable number of minutes a Grant sets the Balance to. Defaults to 30; the app refuses any value above 60.
_Avoid_: session length, limit, duration

**Day Grant**:
The single automatic Grant issued the first moment Restriction is active in a given Day — on joining a Home Network, or at the 4am reset if already joined.

**Tag Grant**:
A Grant issued in response to a Tag Scan. Unlimited in number, costly in effort, and never cumulative.

**Day**:
The period between two 4am resets. At each reset the Balance is wiped to zero and a new Day Grant becomes available.

### Apps

**Blocked App**:
Any installed app that is not an Allowed App. Consumes Balance while in the foreground with the screen on, and is covered by the Block Screen once Balance reaches zero.
_Avoid_: restricted app, locked app

**Allowed App**:
An app exempt from Restriction — never consumes Balance, never blocked.
_Avoid_: whitelisted app, whitelist, exempt app

**System Surface**:
Chrome the system draws over whatever app you are using — the notification shade, the volume
panel, a heads-up notification, the keyboard. Never the app in the foreground, however loudly it
announces itself.
_Avoid_: system app, overlay (that means the Block Screen), systemui

**Block Screen**:
The full-screen overlay drawn over a Blocked App when Balance is zero.
_Avoid_: lock screen (that means something else on Android), paywall, interstitial

### The tag

**Tag**:
The NTAG215 NFC tag paired at setup, physically placed somewhere that makes reaching it inconvenient.

**Tag Scan**:
Reading a tag whose factory UID and written secret both match the paired Tag. Produces a Tag Grant.

**Enforcement Switch**:
The single in-app control that turns all enforcement on and off. Switching it off costs a Tag Scan, the same walk as a Tag Grant, and never also grants time; switching it on is one tap. Until a Tag is paired, off is one tap too.
_Avoid_: pause, master switch, kill switch, disable

**Tamper Log**:
The dated record of every interval during which Restriction was not enforced — whether because the Enforcement Switch was off, or because the app could not run.
_Avoid_: audit log, history, cheat log

## Relationships

- **Restriction** is active if and only if the phone is joined to a **Home Network**; which one makes no difference
- A **Day Grant** and a **Tag Grant** are both **Grants**; they differ only in what triggers them
- Exactly one **Day Grant** is issued per **Day**; **Tag Grants** are unlimited
- One **Tag Scan** produces exactly one **Tag Grant**
- Every installed app is either a **Blocked App** or an **Allowed App** — never both, never neither
- An app whose package name starts with `dev.apoena.` is an **Allowed App** until the user unticks it; every other app is a **Blocked App** until ticked
- Leaving every **Home Network** makes **Restriction** dormant; it does not affect the **Balance**
- **Restriction** is active only when the **Enforcement Switch** is on *and* a **Home Network** is joined
- Switching the **Enforcement Switch** off takes one **Tag Scan**; that scan produces no **Tag Grant**
- Every interval with the **Enforcement Switch** off becomes one **Tamper Log** entry
- A **System Surface** over a **Blocked App** does not pause the **Balance**; the app underneath
  is still the app being used
- The **Balance** does not tick behind the lock screen, whether or not the display is lit
- Digital Wellbeing is always an **Allowed App**, whatever the user picks
- The **Balance** is never greater than the **Grant Size**, by any path
- Changing the **Grant Size** does not alter the current **Balance**; it takes effect at the next **Grant**

## Example dialogue

> **Dev:** "If I'm on a Home Network with zero Balance and I open Spotify, do I see the Block Screen?"
> **Julien:** "Only if Spotify is a Blocked App. If it's an Allowed App, nothing happens — and it wouldn't have burned Balance on the way down either."
>
> **Dev:** "And if I walk out the front door mid-session?"
> **Julien:** "Restriction is off the moment I leave the Home Network."
>
> **Dev:** "And on holiday?"
> **Julien:** "I tick the rental's Wi-Fi as another Home Network. Same Balance, same single Day Grant. Whatever Balance is left just sits there."

## Flagged ambiguities

- "30 minutes" was used to mean both a duration of real time and a meter of app use — resolved: **Balance** is a meter, ticking only during screen-on time in a **Blocked App**.
- "connecting to wifi gives 30 minutes" implied a Grant per connection, which airplane mode would make free — resolved: joining a **Home Network** activates **Restriction**; only the first join each **Day** produces a **Day Grant**.
- a deliberate switch-off and a service killed by the system are indistinguishable to the user and to the app — resolved: both land in the **Tamper Log**, which records "not enforced" rather than accusing.
- "whitelisted" — resolved to **Allowed App**, to pair symmetrically with **Blocked App**.
- "30 minutes more" implied Grants accumulate, which would let a burst of Tag Scans buy an evening — resolved: a **Grant** *sets* the **Balance** to the **Grant Size**, which is therefore a hard ceiling on any single sitting.
- "30 minutes" was both the default and the maximum — resolved: **Grant Size** is user-editable and defaults to 30; the 60-minute ceiling is the part that lives in code and cannot be edited from the app.
- the notification shade and the keyboard were treated as apps you had switched to, which
  stopped the meter until you happened to touch something else — resolved: they are **System
  Surfaces**, and time spent under one belongs to the app underneath.
- the **Enforcement Switch** was a one-tap bypass, which made it cheaper to switch enforcement
  off than to earn more time — resolved: switching off costs a **Tag Scan**, so nothing in the
  app is easier than the walk.
- "first connection each day" would never fire for a phone that stays home overnight — resolved: the **Day Grant** triggers on the first moment **Restriction** is *active* in a **Day**, not on a join event.
