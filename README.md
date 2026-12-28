# Universal Linux Terminal

A no-root Android ARM64 terminal for running a Debian Linux userspace with PRoot.

## Current runtime
- Debian 12 (Bookworm) ARM64 root filesystem.
- PRoot ARM64 downloaded and SHA-256 verified.
- Debian rootfs archive downloaded from Termux PRoot-Distro v4.17.3 and SHA-256 verified before extraction.
- XZ-compressed tar extraction with archive path traversal checks.
- App-private rootfs storage and Android DNS configuration.
- APT package manager (`apt` / `apt-get`).

## First install
1. Install and open the APK.
2. Connect to Wi-Fi; Debian rootfs download is approximately 43 MB compressed.
3. Tap **INSTALL DEBIAN 12 (PRoot + APT)** and wait for extraction.
4. Run:

```sh
apt update
apt upgrade
apt install git python3 python3-pip nodejs npm bash curl wget nano build-essential
```

## Notes
- Existing Alpine installations are not treated as Debian; the installer replaces the old Alpine rootfs with Debian.
- The first install needs several hundred MB of free space after package installation; larger development toolchains need more.
- PRoot does not grant real Android root access and does not provide a separate Linux kernel, systemd, kernel modules, or hardware drivers.
- This app still runs commands as separate shell processes; full PTY features such as interactive nano/vim/top/SSH sessions are not implemented yet.
- Some GitHub projects will not work if they require privileged kernel features, x86 binaries, system services, or desktop services.
- The app does not auto-run scripts from cloned repositories.

## Sources and licenses
- Debian 12 Bookworm rootfs: Termux PRoot-Distro v4.17.3 release asset (ARM64).
- PRoot Android ARM64 build: ahmed-alnassif/proot (AGPL-3.0).
- Apache Commons Compress and XZ for Java.