# Universal Linux Terminal

Android ARM64 terminal project targeting a Debian userspace without root, using PRoot.

## Target device
- Android 8.0+ (API 26+)
- ARM64 / aarch64 devices, including Realme C67 4G
- No root access required

## Planned capabilities
- Debian ARM64 userspace with first-run download and extraction
- PRoot-based interactive Bash session
- APT package management
- Git, Python, Node.js, PHP, SSH, curl, wget, nano and build tools
- GitHub clone/project workspace and Android document picker
- Optional Ubuntu environment in a later release

## Important limitations
Not every Linux command or GitHub repository will run on Android. Kernel modules, privileged operations, hardware drivers, systemd services and software requiring a conventional Linux kernel may not work. Cloned scripts will never run automatically.

## Build status
This first commit is an Android application scaffold. The PRoot and Debian runtime integration is not complete yet; the first APK is only a preview shell and must not be treated as a usable Linux environment.

## Build
GitHub Actions builds a debug APK and uploads it as an artifact on each push to main.
