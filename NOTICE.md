# Third-party notices — TuxTerm

TuxTerm is licensed under the GNU General Public License v3.0 (see `LICENSE`).
It bundles or uses the following third-party components:

## proot (Termux fork)

- Files: `app/src/main/jniLibs/arm64-v8a/libproot.so`,
  `app/src/main/jniLibs/arm64-v8a/libproot-loader.so`,
  `app/src/main/jniLibs/x86_64/libproot.so`,
  `app/src/main/jniLibs/x86_64/libproot-loader.so`
- Source: https://github.com/termux/proot (commit `3c6aa6f8ec7a3bb6dd7b5f694d065b34ff89dec1`)
- Static binaries taken from the RedTerm project:
  https://github.com/GlobalTechInfo/RedTerm (commit `709a5c6c015cb5058343877c95e2decf8615123e`)
- License: GNU General Public License v2.0 (`licenses/GPL-2.0.txt`)

## xterm.js

- File: `app/src/main/assets/www/xterm.js` (5.3.0)
- Source: https://github.com/xtermjs/xterm.js
- License: MIT (`licenses/xterm-license.txt`)

## xterm-addon-fit

- File: `app/src/main/assets/www/xterm-addon-fit.js` (0.8.0)
- Source: https://github.com/xtermjs/xterm.js
- License: MIT (`licenses/xterm-addon-fit-license.txt`)

## Apache Commons Compress

- Dependency: `org.apache.commons:commons-compress:1.26.2`
- Source: https://commons.apache.org/proper/commons-compress/
- License: Apache License 2.0

## XZ for Java

- Dependency: `org.tukaani:xz:1.10`
- Source: https://tukaani.org/xz/java.html
- License: Public Domain

## Linux root filesystems

Downloaded at runtime from official sources and not redistributed with the app:

- Ubuntu Base 24.04 LTS — https://cdimage.ubuntu.com/ubuntu-base/
- Debian 12 Bookworm (debuerreotype) — https://github.com/debuerreotype/docker-debian-artifacts
- Alpine Linux 3.20 — https://alpinelinux.org/downloads/

Each distribution keeps its own licenses inside the rootfs.
