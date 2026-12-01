# MyOS Android Prototype

MyOS is a mobile desktop-style shell prototype built with Kotlin, Jetpack Compose and a C++ JNI library.

## Included

- Touch-friendly desktop shell with Start/app drawer, taskbar and switchable panels.
- App-private virtual directory tree rooted at `files/C/`:
  - `C/System`
  - `C/Users/Guest/Desktop`
  - `C/Users/Guest/Downloads`
  - `C/Users/Guest/Documents`
  - `C/Program Files`
- Import of Windows `.exe` files through Android's document picker into the private sandbox.
- JNI call from Kotlin to C++ for safe PE header and section-table inspection.
- Native `MessageBoxA` demonstration stub.

## Important limitation

This prototype does **not** execute Windows programs. PE parsing is not CPU emulation. A real x86/x64-on-ARM execution environment still needs a compatible Wine/Win32 layer, Box64/Box86 (or another suitable translator), graphics/audio/input integration, and extensive device testing. The demo `MessageBoxA` function is only a native stub and is not a Windows `user32.dll` implementation.

Imported files are copied into app-private storage and are only inspected by this build. Do not treat this prototype as a safe or compatible Windows executable runner.

## Build locally

Requirements:
- JDK 17
- Android SDK Platform 35 and Build Tools 35.0.0
- Android NDK 27.0.12077973
- CMake 3.22.1
- Gradle 8.9

Then run:

```bash
gradle --no-daemon clean assembleDebug
```

APK output:

```
app/build/outputs/apk/debug/app-debug.apk
```

## CI build

Every push to `main` runs the GitHub Actions workflow at `.github/workflows/android-apk.yml`. A successful run uploads `myos-debug-apk` as a workflow artifact.
