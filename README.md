# Universal Linux Terminal

Android ARM64 terminal running Debian 12 Bookworm through PRoot without Android root.

## Interactive terminal (v0.3)

- xterm.js terminal emulator with ANSI colors, cursor control, scrollback, and terminal resize.
- Native Android POSIX PTY bridge: persistent foreground shell, bidirectional input/output, Ctrl+C, Ctrl+D, Tab, Esc, and arrow-key buttons.
- Bash login shell in Debian rootfs.
- Debian APT package manager.
- ARM64 native library only; intended for 64-bit ARM Android devices.

## Install Debian

1. Open the app with internet access.
2. Tap INSTALL DEBIAN and wait for the root filesystem setup.
3. Run:

```sh
apt update
apt install git python3 python3-pip nodejs npm bash nano vim-tiny procps openssh-client
```

For compilers:

```sh
apt install build-essential cmake
```

## Limitations and safety

- PRoot is user-space emulation of filesystem/root identity; it does not grant Android kernel root, load kernel modules, or provide systemd or hardware drivers.
- PTY support enables interactive terminal programs, but compatibility still depends on the program, Android kernel, and PRoot.
- The app runs one interactive terminal session; multiple tabs, background session persistence, and a full Linux desktop are not implemented.
- Do not assume every GitHub repository can run on Android ARM64. Projects requiring x86-only binaries, privileged kernel features, Docker daemon, system services, or desktop GPU access may fail.
- Cloned repository scripts are not auto-executed.

## Build

GitHub Actions installs xterm.js assets from npm, Android NDK 27.2.12479018 and CMake 3.22.1, then builds the APK for arm64-v8a.

## Third-party components

- Debian 12 rootfs from Termux PRoot-Distro.
- PRoot ARM64 binary from ahmed-alnassif/proot.
- xterm.js and addon-fit.
- Apache Commons Compress and XZ for Java.
