default:
    @just --list

# Install on the connected phone, without tracing.
install:
    ./gradlew installDebug

alias quiet := install

# Run the unit tests.
test:
    ./gradlew test

# Install a tracing build. It names every app you open, so: reproduction only.
trace:
    ./gradlew installDebug -PtraceClock=true

# Follow the trace live.
logs:
    adb logcat -s AnalogyClock:D -v time

# Dump what the phone recorded so far, instead of following it.
logs-dump:
    adb logcat -d -s AnalogyClock:D -v time

# Hold hours of trace rather than minutes, so it survives unplugging. Resets on reboot.
logs-keep:
    adb logcat -G 16M

# Wipe the trace off the phone and put the buffer back to its default size.
logs-clear:
    adb logcat -c
    adb logcat -G 256K

# What the phone thinks the Balance is, right now.
balance:
    @left=$(adb shell dumpsys notification --noredact | grep -o "[0-9]* min left" | head -1); \
        echo "${left:-no Balance notification — Restriction is not active}"
