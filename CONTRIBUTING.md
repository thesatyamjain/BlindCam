# Contributing to BlindCam

## Prerequisites
- **JDK 17**
- **Android SDK** (API 34, Build-Tools 34.0.0+)

## Local Verification
Run unit tests, strict Android Lint, and build the debug APK before opening a pull request:

```powershell
.\gradlew.bat test lintRelease assembleDebug
```

## Code Standards
- Follow the [`.editorconfig`](.editorconfig) formatting rules and official Kotlin code style (`kotlin.code.style=official`).
- All interactive UI controls must meet the `48dp` minimum touch target and provide TalkBack `semantics` / `contentDescription`.
- Keep all recording operations strictly local (`MediaStore` `Movies/BlindCam/`); do not add network permissions or analytics SDKs.
