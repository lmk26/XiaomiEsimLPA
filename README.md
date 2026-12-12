# Xiaomi eSIM LPA

A Magisk/KernelSU module trying to add native eSIM management support for Xiaomi devices with MIUI and Xiaomi HyperOS, made for devices with removable eSIM chips (such as 5ber or eSIM.me) or built-in eSIM chips, but running ROM variants (CN) that lack eSIM support.

![screenshot](https://github.com/user-attachments/assets/6065297c-ea7d-4b3b-ba03-9b6462a29186)

> [!NOTE]
> 5ber Ultra is not supported, use Standard or Premium instead(both using the same hardware).

## Tested devices

- diting (Xiaomi 12T Pro/Redmi K50 Ultra)
- marble (Redmi Note 12 Turbo/POCO F5 5G)
- houji (Xiaomi 14)
- fuxi (Xiaomi 13)
- socrates (Redmi K60 Pro)
- alioth (Redmi K40, MIUI 14 Android 13, 5ber in SIM slot 2)

### Redmi K40

On alioth running MIUI 14 (Android 13), install the module with Magisk,
enable Zygisk and reboot with a removable eUICC in slot 2. No LSPosed
plugin is needed. Uninstall the old local title plugin if you used it.

* In v5, the switch under **Dual SIM & mobile networks** disables or
  enables cellular service for the current removable eSIM in slot 2.
  Disabling service disconnects calls, SMS and mobile data on that
  subscription. The profiles stay on the card. The phone may display
  an empty slot while the service is disabled.
* The settings screen reads the actual subscription state.
  Re-enable service before removing this module or disabling Zygisk.
  Android stores the disabled state separately from the UI preference.
* The profile list shows the first line of a nickname with a newline
  followed by `t:`. An empty first line falls back to eSIM with the last
  four digits when available. The original on-card nickname is preserved.
* On boot the service initializes an unset preference for a removable
  eUICC. Reboot after replacing the
  eUICC with a regular SIM. Once the SIM is loaded or PIN/PUK locked,
  the service restores a preference it initialized. Uninstall also
  restores that preference if it is still enabled.

The optional arm64 library is removed at installation on other models
and OS versions. It targets only the primary user's phone settings and
Xiaomi LPA processes. Without Zygisk, the boot script still runs but
the original MIUI switch may fail and multiline names may display incorrectly.

### Build

Use JDK 17, Python 3.10+, Android SDK platform 34, build tools 35.0.0
and NDK r27c. With ANDROID_HOME and ANDROID_NDK_HOME set, run
`python zygisk/build.py` or pass `--sdk <path> --ndk <path>`.
The script builds the embedded DEX, writes `module/zygisk/arm64-v8a.so`
and creates a flashable ZIP at the repository root. The Zygisk API header
is from the [official sample](https://github.com/topjohnwu/zygisk-module-sample).
