# External Native Libraries Provenance & Auditing

This document details the origin, upstream revisions, licensing, and modifications of all vendored native source code located in `external/`.

These native libraries are built directly from source by `scripts/build_native_libs.sh` during development and F-Droid CI builds without network access, ensuring complete auditability and reproducible builds.

---

## 1. PRoot (`external/proot`)

* **Upstream Repository**: [https://github.com/termux/proot](https://github.com/termux/proot)
* **Recorded Upstream Commit**: `7266fb3e8516535682f5a9c8f3a7e70f6506eddb` (branch: `master`)
* **Upstream Authors**: Termux Team, Cédric Vincent, and contributors
* **License**: GNU General Public License v2.0 or later (GPL-2.0-or-later)
* **License File**: [`external/proot/COPYING`](external/proot/COPYING)
* **Target Output**: `libproot.so`, `libproot_loader.so`, `libproot_loader32.so`
* **Purpose**: User-space `ptrace`-based system call interception and rootless filesystem virtualization (chroot / mount simulation) on Android.
* **Modifications**: C source tree copied from upstream `src/`. Header include `<string.h>` added to `extension/ashmem_memfd/ashmem_memfd.c` for Android NDK Clang compatibility.

---

## 2. libandroid-shmem (`external/libandroid-shmem`)

* **Upstream Repository**: [https://github.com/termux/libandroid-shmem](https://github.com/termux/libandroid-shmem)
* **Recorded Upstream Commit**: `7f0bd7e25dbdd146265aff7c6a890029e374622d` (branch: `master`)
* **Upstream Authors**: Termux Team, Fredrik Fornwall
* **License**: BSD 2-Clause / MIT-style
* **License File**: [`external/libandroid-shmem/LICENSE`](external/libandroid-shmem/LICENSE)
* **Target Output**: `libandroid-shmem.so`
* **Purpose**: Translates System V Shared Memory (`shmget`, `shmat`, `shmdt`, `shmctl`) calls into Android `ashmem` / `memfd` file descriptors, enabling X11, VNC, and graphical apps to share memory buffers on Android.
* **Modifications**: None.

---

## 3. talloc (`external/talloc`)

* **Upstream Source**: Samba Project ([https://www.samba.org/ftp/talloc/](https://www.samba.org/ftp/talloc/) / [https://gitlab.com/samba-team/samba](https://gitlab.com/samba-team/samba))
* **Version**: `2.4.2`
* **Upstream Authors**: Andrew Tridgell, Stefan Metzmacher, and the Samba Team
* **License**: GNU Lesser General Public License v3.0 or later (LGPL-3.0-or-later)
* **License File**: [`external/talloc/LICENSE`](external/talloc/LICENSE)
* **Target Output**: `libtalloc.so`
* **Purpose**: Hierarchical reference-counted memory allocation library utilized internally by PRoot.
* **Vendoring Rationale**: Upstream talloc is developed within the multi-gigabyte Samba monorepo and employs a complex Waf build system requiring Python and host configuration checks. The core C sources (`talloc.c`, `talloc.h`, `config.h`, `replace.h`) are vendored directly so `scripts/build_native_libs.sh` can compile `libtalloc.so` cleanly with the Android NDK Clang toolchain in an isolated, offline environment.

---

## 4. Termux:X11 / Lorie (`x11/src/main/cpp`)

* **Upstream Repository**: [https://github.com/termux/termux-x11](https://github.com/termux/termux-x11)
* **Recorded Upstream Commit**: `71828abf67f43d1d8198b2e88d3888cef4441c13` (branch: `master`)
* **Upstream Authors**: Termux Team, Oleg Oshmyanko (`twaik`), and contributors
* **License**: GNU General Public License v3.0 (GPL-3.0)
* **License File**: [`x11/LICENSE`](../x11/LICENSE)
* **Target Output**: `libXlorie.so` (built via CMake in `:x11`)
* **Vendored Submodule Commits**:
  * `bzip2`: `6a8690fc8d26c815e798c588f796eabe9d684cf0`
  * `libepoxy`: `c84bc9459357a40e46e2fec0408d04fbdde2c973`
  * `libfontenc`: `780d1f6f192a331de7b298a96e23ebc44d2a884b`
  * `libtirpc`: `5ca4ca92f629d9d83e83544b9239abaaacf0a527`
  * `libx11`: `b8d5a7046a98a244ee8ca3c9c07fd617c800dde2`
  * `libxau`: `a9c65683e68b3a4349afee5d7673b393fb924d2e`
  * `libxcvt`: `dd8631c61465cc0de5e476c7a98e56528d62b163`
  * `libxdmcp`: `1192d3bc407348ff316bd3bffc791b3ac73f591b`
  * `libxfont`: `975cc6526e892c6fad8fa49d0fef58565fbaa003`
  * `libxkbfile`: `42e5dedd7fd3c7c73f3870a8751893c03c1afc69`
  * `libxshmfence`: `89f064748554e11832a3ec783945e1f4c7fe846e`
  * `libxtrans`: `cf05ba4a10c90da2c63805a5375e983b174e28b0`
  * `pixman`: `9cc163c9da0fb4da430641715313d95a6ec466d9`
  * `xkbcomp`: `2c7789785981ad1fce3858c726615b49293f7de0`
  * `xorgproto`: `6d3907b6d5dc4aa7d7ee6ee5d7d8714e7466630b`
  * `xserver`: `7dbd8d0dd1929c2011009fd1770c8aa470df97fb`
* **Purpose**: Embedded X.Org display server (`libXlorie.so`) rendering directly to an Android `Surface` over shared memory without VNC.
* **Modifications**: Updated JNI class/method bindings in `lorie/cmdentrypoint.cpp` and `lorie/activity.cpp` to target `com.devwithzachary.completelinuxinstaller.x11.X11ServerBridge` and `X11SurfaceView`, removed Termux-specific `libtermux-exec.so` `LD_PRELOAD` and `MainActivity` freeform-windowing hooks, and added inline cursor compositing in `lorie/renderer.cpp` when no separate cursor surface is attached.
