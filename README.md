# Universal Linux Terminal

A no-root Android ARM64 terminal that installs a lightweight Linux userspace inside the app's private storage.

## Current implementation

- Android Kotlin app with terminal-style command interface.
- Downloads a PRoot ARM64 binary and verifies its published SHA-256 digest.
- Downloads the official Alpine Linux 3.25.0 aarch64 minirootfs and verifies the mirror-provided SHA-256 checksum before extraction.
- Extracts the root filesystem into app-private storage with archive path checks.
- Runs commands inside the Linux userspace through PRoot.
- Supports basic command history in memory, stop button, and Android-shell fallback before installation.

## Install Linux environment

1. Install and open the APK.
2. Connect to Wi-Fi (recommended).
3. Tap **INSTALL LINUX (PRoot + Alpine)** and wait for download and extraction.
4. Run `apk update`.
5. Install tools, for example:
   ```sh
   apk add bash git python3 py3-pip nodejs npm curl wget nano
   ```

The first root filesystem download is approximately 4 MB compressed; package installations require additional storage and data.

## Important: distro status

The current runtime is **Alpine Linux**, so its package manager is `apk`, not Debian/Ubuntu `apt`. Debian/Ubuntu support is not yet implemented. The app is not yet a full interactive PTY terminal: commands run as separate shell processes, so interactive programs such as `nano`, `vim`, `top`, and interactive SSH sessions are not supported yet.

## Device compatibility and limits

- Android 8.0+ (API 26+) and ARM64/aarch64.
- Designed for unrooted Android devices such as Realme C67 4G.
- PRoot does not provide a real Linux kernel, root privileges, kernel modules, systemd, or hardware drivers.
- Some GitHub projects will not work because they need unsupported kernel features, privileged operations, x86 binaries, or desktop services.
- Commands run under the app's Android UID. PRoot's fake-root mode does not grant Android root access.
- The app does not auto-run scripts from cloned repositories.

## Build

GitHub Actions builds a debug APK and uploads it as `universal-linux-terminal-debug`.

## Third-party components

- PRoot Android ARM64 build: `ahmed-alnassif/proot`, distributed under AGPL-3.0. See its upstream repository and license.
- Alpine Linux minirootfs: official Alpine Linux distribution.
- Apache Commons Compress and XZ for Java: archive extraction libraries.
