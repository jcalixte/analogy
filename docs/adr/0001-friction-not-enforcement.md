# Enforce Restriction with an AccessibilityService, not Device Owner

Android offers no way for an ordinary app to block other apps. The genuinely
tamper-proof route is Device Owner provisioning over ADB (`dpm set-device-owner`
plus `setPackagesSuspended()`), which also makes the app un-uninstallable — but on
current Android it fails if any account already exists on the device, so adopting it
means factory-resetting a daily-driver Pixel. We chose an `AccessibilityService` that
detects the foreground app and draws a Block Screen over it: installable like a normal
app, no reset, and reliable on stock Android where no OEM battery manager kills it.

## Consequences

The app is friction, not a lock. Restriction can be lifted in about fifteen seconds by
disabling the service in Settings. Two further bypasses were surfaced and **deliberately
accepted** rather than engineered against, because hardening one door while others stand
open buys nothing:

- Turning wifi off means the **Home Network** is not joined, so **Restriction** never
  activates and the phone is unlimited on mobile data.
- The **Tag** can be re-paired freely at any time, including to a spare tag kept somewhere
  convenient.

The design responds to this by recording rather than resisting: a **Tamper Log** notes every
interval the app could not enforce **Restriction**. If tamper-proofing ever becomes the
actual requirement, this decision is expensive to revisit — it means a factory reset.
