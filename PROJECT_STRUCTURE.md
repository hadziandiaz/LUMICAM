# LUMICAM Android Project Structure

## Directory Layout

```
LUMICAM/
├── app/                                          # Android application module
│   ├── src/main/
│   │   ├── kotlin/com/lumicam/              # Kotlin source code
│   │   │   ├── MainActivity.kt              # Application entry point
│   │   │   ├── camera/                      # Camera module
│   │   │   │   ├── core/
│   │   │   │   │   └── CameraManager.kt    # CameraX integration
│   │   │   │   └── permissions/
│   │   │   │       └── CameraPermissionManager.kt
│   │   │   └── ui/                          # User interface
│   │   │       ├── camera/
│   │   │       │   └── CameraScreen.kt     # Main camera UI
│   │   │       └── theme/
│   │   │           ├── Theme.kt            # Material3 theme
│   │   │           └── Type.kt             # Typography
│   │   ├── res/                             # Android resources
│   │   │   └── values/
│   │   │       ├── colors.xml              # Liquid Glass color palette
│   │   │       ├── strings.xml             # App strings
│   │   │       └── themes.xml              # Material theme
│   │   ├── xml/                             # XML configurations
│   │   │   ├── data_extraction_rules.xml   # Data extraction config
│   │   │   └── backup_scheme.xml           # Backup configuration
│   │   └── AndroidManifest.xml              # App manifest
│   ├── build.gradle.kts                      # App build configuration
│   └── proguard-rules.pro                    # Code obfuscation rules
│
├── gradle/
│   └── wrapper/
│       └── gradle-wrapper.properties         # Gradle wrapper config
│
├── build.gradle.kts                          # Root Gradle config
├── settings.gradle.kts                       # Settings and repositories
├── gradle.properties                         # Gradle properties
├── gradlew.bat                               # Gradle wrapper (Windows)
├── README.md                                 # Project documentation
├── DEVELOPMENT_LOG.md                        # Development log
└── .gitignore                                # Git ignore rules
```

## Module Organization

### camera/
Handles all camera-related functionality:
- **core/** - CameraX integration, preview binding, photo capture
- **permissions/** - Runtime permission management
- **video/** (upcoming) - Video recording engine
- **diagnostics/** (upcoming) - Camera capability detection

### ui/
Presentation layer with Jetpack Compose:
- **camera/** - Main camera screen with Liquid Glass design
- **theme/** - Material3 theme, colors, typography
- **pro/** (upcoming) - Professional mode UI
- **video/** (upcoming) - Video mode UI
- **filters/** (upcoming) - Filter selection UI
- **gallery/** (upcoming) - Gallery interface
- **settings/** (upcoming) - Settings screen

### processing/ (Upcoming)
Image and video processing:
- **hdr/** - Multi-frame HDR processing
- **night/** - Low-light enhancement
- **stabilization/** - Video stabilization
- **filters/** - Filter engine
- **lut/** - LUT processing

### Others (Upcoming)
- **ai/** - AI enhancement models
- **gallery/** - Media gallery and viewer
- **editor/** - Photo/video editor
- **data/** - Data models and repositories

## Build Configuration

### build.gradle.kts
Specifies:
- SDK versions (min 31, target 34)
- Kotlin version (1.9.21)
- Compose integration
- Dependencies for CameraX, Coroutines, Material3
- ProGuard rules

### gradle.properties
- JVM memory settings
- AndroidX support
- Kotlin style settings
- Parallel builds enabled

### settings.gradle.kts
- Maven repositories (google, mavenCentral)
- Root project name: "LUMICAM"
- App module inclusion

## Key Dependencies

### Core Android
- androidx.core:core-ktx:1.12.0
- androidx.lifecycle:lifecycle-runtime-ktx:2.6.2
- androidx.activity:activity-compose:1.8.1

### Jetpack Compose
- androidx.compose.ui:ui
- androidx.compose.material3:material3:1.1.2
- androidx.compose.foundation:foundation
- androidx.compose.animation:animation

### Camera
- androidx.camera:camera-core:1.3.1
- androidx.camera:camera-camera2:1.3.1
- androidx.camera:camera-lifecycle:1.3.1
- androidx.camera:camera-view:1.3.1
- androidx.camera:camera-camera2-interop:1.3.1

### Async
- org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3
- org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3

## Resources

### colors.xml
Liquid Glass color palette:
- Primary: #FF1A1A1A (dark)
- Glass: Translucent colors with alpha
- Accent: #FF00D4FF (cyan), warm, cool
- Functional: Error, success, warning

### strings.xml
App strings:
- Permissions messages
- UI button labels
- Toast notifications

### themes.xml
Material3 dark theme with:
- Primary dark color
- Status bar styling
- Navigation bar styling

## Configuration Files

### AndroidManifest.xml
- Camera, audio, and storage permissions
- Hardware features declaration
- MainActivity configuration
- Activity export settings

### data_extraction_rules.xml
Cleartext traffic policy for data extraction

### backup_scheme.xml
Backup inclusion/exclusion rules:
- Includes: shared preferences, database, files
- Excludes: cache, code_cache

### .gitignore
Excludes:
- Build artifacts (.gradle, build/, *.apk)
- IDE files (.idea, *.iml)
- Generated files (*.class, bin/, gen/)
- OS files (Thumbs.db, .DS_Store)

## Build Commands

```bash
# Clean build
./gradlew clean

# Build debug APK
./gradlew build

# Build release APK (requires signing)
./gradlew assembleRelease

# Install debug APK
./gradlew installDebug

# Run on device/emulator
./gradlew run

# Run tests
./gradlew test

# Generate documentation
./gradlew dokka
```

## Naming Conventions

### Kotlin Classes
- Activities: `*Activity`
- Managers: `*Manager`
- Screens/Composables: `*Screen`, `*Panel`
- Utilities: `*Util`, `*Helper`

### Packages
- `com.lumicam.camera` - Camera logic
- `com.lumicam.ui` - User interface
- `com.lumicam.processing` - Image/video processing
- `com.lumicam.data` - Data models

### Resources
- Colors: `color_name` (e.g., `primary`, `glass_light`)
- Strings: `descriptive_name` (e.g., `permission_camera`)
- Themes: `Theme.*`

## Development Workflow

1. **Create Feature Branch**
   ```bash
   git checkout -b feature/feature-name
   ```

2. **Make Changes**
   - Create files in appropriate modules
   - Follow naming conventions
   - Add proper documentation

3. **Build & Test**
   ```bash
   ./gradlew build
   ./gradlew installDebug
   ```

4. **Commit & Push**
   ```bash
   git add .
   git commit -m "feat: add feature description"
   git push origin feature/feature-name
   ```

5. **Create Pull Request**
   - Describe changes clearly
   - Reference any related issues

## Performance Considerations

- **Target Device**: POCO M3 Pro 5G (RAM-limited)
- **UI Thread**: Main thread for UI only
- **Camera**: Executor for background operations
- **Coroutines**: For async operations
- **GPU**: Planned for filter processing

## Security

- **Permissions**: Runtime permission checks
- **ProGuard**: Enabled for release builds
- **Cleartext**: Disabled for HTTPS
- **Sensitive Data**: Not stored in code

## Future Improvements

- Module splitting for feature-on-demand
- Dynamic feature modules
- Offline capability
- Cloud sync
- Analytics integration
