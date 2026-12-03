# LUMICAM Quick Start Guide

## Prerequisites

Before building and running LUMICAM, ensure you have:

### Required Software
- **Java Development Kit (JDK)**: 11 or higher
  - Download: https://www.oracle.com/java/technologies/downloads/
  - Set `JAVA_HOME` environment variable

- **Android SDK**: API 34
  - Download via Android Studio or standalone tools
  - Set `ANDROID_HOME` environment variable

- **Gradle**: 8.2 or higher (bundled with Gradle Wrapper)
  - Project uses Gradle Wrapper - no separate installation needed

- **Git**: For version control

### Hardware
- **Development Device**: POCO M3 Pro 5G or emulator
  - Android 13 (API level 31+)
  - Camera support
  - Minimum 3GB RAM recommended

## Setup Instructions

### 1. Environment Setup

#### Windows
```powershell
# Check Java installation
java -version

# Check Android SDK
dir %ANDROID_HOME%
dir %JAVA_HOME%

# Set environment variables (if needed)
setx JAVA_HOME "C:\Program Files\Java\jdk-11"
setx ANDROID_HOME "C:\Users\%USERNAME%\AppData\Local\Android\Sdk"
```

#### macOS/Linux
```bash
# Check Java
java -version

# Set environment variables in ~/.bash_profile or ~/.zshrc
export JAVA_HOME=/path/to/jdk
export ANDROID_HOME=$HOME/Android/Sdk
export PATH=$PATH:$ANDROID_HOME/tools:$ANDROID_HOME/platform-tools
```

### 2. Project Setup

```bash
# Clone/navigate to project
cd LUMICAM

# Verify Gradle wrapper
ls gradle/wrapper/gradle-wrapper.jar
```

### 3. Build Project

```bash
# Clean build
./gradlew clean

# Build debug APK
./gradlew build

# Or build and immediately install
./gradlew installDebug
```

## Running on Device

### Connect Device
```bash
# Check connected devices
adb devices

# Enable USB debugging on device:
# Settings > Developer Options > USB Debugging
```

### Install & Run
```bash
# Install debug APK
./gradlew installDebug

# Run the app
./gradlew run

# View logs
adb logcat | grep LUMICAM
```

## Troubleshooting

### Build Issues

**Error: "JAVA_HOME not set"**
```bash
# Windows
setx JAVA_HOME "C:\Program Files\Java\jdk-11"

# macOS/Linux
export JAVA_HOME=/usr/libexec/java_home
```

**Error: "ANDROID_HOME not set"**
```bash
# Windows
setx ANDROID_HOME "%USERPROFILE%\AppData\Local\Android\Sdk"

# macOS/Linux
export ANDROID_HOME=$HOME/Library/Android/Sdk
```

**Error: "Gradle sync failed"**
```bash
# Update Gradle wrapper
./gradlew wrapper --gradle-version 8.2

# Clean and rebuild
./gradlew clean build
```

### Runtime Issues

**Camera Permission Denied**
- Go to: Settings > Apps > LUMICAM > Permissions
- Enable Camera, Microphone, and Storage

**Camera Preview Not Showing**
- Check if another app is using camera
- Restart device
- Clear app cache: `adb shell pm clear com.lumicam`

**App Crashes on Startup**
```bash
# View crash logs
adb logcat -s LUMICAM

# Check Android version
adb shell getprop ro.build.version.release
```

**Low Performance**
- Close background applications
- Reduce screen brightness
- Disable live effects in settings (when available)

## Development Workflow

### Making Changes

1. **Edit Kotlin Source**
   ```bash
   # Modify files in app/src/main/kotlin/com/lumicam/
   nano app/src/main/kotlin/com/lumicam/MainActivity.kt
   ```

2. **Build & Test**
   ```bash
   ./gradlew build
   ./gradlew installDebug
   ```

3. **View Results**
   ```bash
   adb logcat | grep LUMICAM
   ```

### Adding New Features

1. **Create new Kotlin file** in appropriate module
2. **Follow naming conventions**: `FeatureManager.kt`, `FeatureScreen.kt`
3. **Add dependencies** to `app/build.gradle.kts` if needed
4. **Build and test** with `./gradlew build`

### Code Style

```kotlin
// Follow Kotlin official style guide
// - 4 spaces indentation
// - Camel case for functions and variables
// - PascalCase for classes
// - UPPER_SNAKE_CASE for constants

// Example
class CameraManager(private val context: Context) {
    private var isRecording = false
    
    fun startRecording() {
        isRecording = true
    }
}
```

## Project Structure Quick Reference

```
LUMICAM/
├── app/src/main/kotlin/com/lumicam/
│   ├── camera/              ← Camera logic
│   │   ├── core/
│   │   └── permissions/
│   ├── ui/                  ← User interface
│   │   ├── camera/
│   │   └── theme/
│   └── MainActivity.kt
│
├── app/src/main/res/
│   ├── values/              ← Colors, strings, themes
│   └── xml/                 ← Configurations
│
└── Gradle/build files
```

## Common Commands

```bash
# Build
./gradlew build                    # Full build
./gradlew assembleDebug            # Debug APK only
./gradlew assembleRelease          # Release APK

# Install & Run
./gradlew installDebug             # Install to device
./gradlew run                      # Run app on device
./gradlew uninstallDebug           # Uninstall app

# Clean
./gradlew clean                    # Clean build directory
./gradlew cleanBuildCache          # Clean cache

# Debug
./gradlew --scan                   # Generate build scan
./gradlew build --profile          # Profile build performance

# IDE Integration
./gradlew idea                     # Generate IntelliJ IDEA files
./gradlew eclipse                  # Generate Eclipse files
```

## Documentation Files

- **README.md** - Project overview and roadmap
- **DEVELOPMENT_LOG.md** - Detailed development log
- **PROJECT_STRUCTURE.md** - Architecture and structure
- **PHASE1_SUMMARY.md** - Phase 1 completion summary
- **QUICK_START.md** - This file

## Next Steps

After successful build and device testing:

1. **Phase 2**: Camera Diagnostics
   - Run camera capability detection
   - Optimize for wide FOV
   - Implement zoom controls

2. **Phase 3**: Professional Photo Mode
   - Manual ISO control
   - Shutter speed selection
   - RAW capture support

3. **Phase 4+**: Advanced Features
   - Video recording
   - Filters and effects
   - HDR and Night mode

## Support & Resources

### Official Documentation
- Jetpack Compose: https://developer.android.com/jetpack/compose
- CameraX: https://developer.android.com/training/camerax
- Android Development: https://developer.android.com

### Community
- Stack Overflow: Tag with `android`, `kotlin`, `camerax`
- Jetpack Compose Slack Community

## Performance Tips

### For Smooth Experience
1. Use Android 13 or higher
2. Close background applications
3. Ensure at least 3GB free RAM
4. Use USB 3.0 for faster data transfer
5. Keep device cool during recording

### For Better Battery Life
1. Disable live previews when not needed
2. Use lower resolution for video
3. Disable stabilization in settings
4. Reduce screen brightness

## Security & Privacy

- LUMICAM requests only necessary permissions
- Camera and microphone access are explicit
- No data is collected or transmitted
- All processing happens on-device

---

**Version**: 1.0
**Last Updated**: 2026-12-03
**Status**: Phase 1 Complete, Ready for Testing
