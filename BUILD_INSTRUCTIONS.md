# 🚀 BUILD LUMICAM VIA ANDROID STUDIO - STEP BY STEP

## LANGKAH 1: BUKA PROJECT DI ANDROID STUDIO

1. **Buka Android Studio**
2. **Click "Open"** (atau File → Open)
3. **Navigate ke:**
   ```
   C:\Users\User\Downloads\aroma-culture (7)\aroma-culture
   ```
4. **Click "OK"** → Project akan load

---

## LANGKAH 2: TUNGGU GRADLE SYNC

Pertama kali buka project:
- Gradle akan sync dependencies
- Mungkin ambil 2-3 menit
- Lihat progress di bawah Android Studio
- **Jangan close sampai selesai!**

Status akan berubah:
```
"Gradle sync started..."
↓
"Downloading dependencies..."
↓
"Building..."
↓
"✅ Gradle sync completed successfully"
```

---

## LANGKAH 3: CONNECT HP VIA USB

1. **Hubungkan HP ke laptop dengan USB cable**
2. **Di HP, buka Settings:**
   - Developer Options
   - Turn ON "USB Debugging"
   - Approve request dari laptop (Allow)

3. **Di Android Studio, cek device:**
   - Lihat top toolbar
   - Device dropdown harus show HP Anda
   - Contoh: "Poco M3 Pro 5G"

---

## LANGKAH 4: BUILD & INSTALL

**Option A: Via Run Button (EASIEST)**
1. Click ▶️ **Run** button (top toolbar)
2. Pilih device (HP Anda)
3. Click OK
4. Tunggu ~1-2 menit untuk build
5. APK install otomatis ke HP ✅

**Option B: Via Menu**
1. Click **Run** (top menu)
2. Click **Run 'app'**
3. Select device → OK
4. Wait for build & install

**Option C: Via Build Menu**
1. Click **Build** → **Build Bundle(s) / APK(s)** → **Build APK(s)**
2. Lihat notification "APK(s) built successfully"
3. Click **Analyze APK** atau **Show in folder**
4. Manual transfer ke HP (optional)

---

## LANGKAH 5: TUNGGU BUILD COMPLETE

Progress bar akan muncul:
```
"Gradle build running..."

[████████████░░░░░] 60%

✅ "Build successful"
```

Waktu build:
- **First build**: 2-5 menit (download dependencies)
- **Subsequent builds**: 30-60 detik

---

## LANGKAH 6: APPROVE INSTALLATION DI HP

1. Build selesai → HP akan vibrate
2. Layar HP akan minta permission:
   ```
   "Do you want to install LUMICAM?"
   [Cancel] [Install]
   ```
3. Click **Install**
4. Tunggu ~10-20 detik
5. ✅ App installed!

---

## LANGKAH 7: LAUNCH APP

Setelah install:
- HP akan show "App installed successfully"
- Click **Open** untuk launch, atau
- Swipe up → Find "LUMICAM" in app drawer

**First Launch:**
- App akan minta permissions (Camera, Microphone, Storage)
- Approve semua
- Splash screen akan muncul
- Ready to use! 🎉

---

## TROUBLESHOOTING

**Masalah: Device tidak muncul di Android Studio**
```
Solusi:
1. Disconnect & reconnect USB cable
2. Di HP: Settings → Developer Options → USB Debugging (OFF → ON)
3. Restart Android Studio
4. Restart HP
```

**Masalah: "Build Failed"**
```
Solusi:
1. Click Build → Clean Project
2. Click Build → Rebuild Project
3. Tunggu sync dependencies selesai
4. Try again
```

**Masalah: "Gradle sync failed"**
```
Solusi:
1. File → Invalidate Caches
2. Restart Android Studio
3. Wait for auto sync
4. If still fails: File → Sync Now
```

**Masalah: APK install timeout**
```
Solusi:
1. Disconnect & reconnect USB
2. Enable "Install via USB" di phone settings
3. Try again
```

---

## ✅ AFTER SUCCESSFUL BUILD

Aplikasi sudah ready di HP!

**Test Features:**
- Tap camera icon → Photo preview
- Tap shutter → Capture photo
- Tap video → Record video
- Tap gallery → Browse media
- Try filters, stabilization, etc.

**What to Check:**
- ✅ Camera preview smooth (60 FPS target)
- ✅ Photos save to gallery
- ✅ Videos record properly
- ✅ No crashes or errors
- ✅ UI responsive

---

## 📊 BUILD INFO

```
App Name:        LUMICAM
Package:         com.lumicam
Version:         1.0.0
Min SDK:         31 (Android 12)
Target SDK:      34 (Android 14)
Build Type:      debug (development build)
Size:            ~80-100MB (debug APK on device)
Permissions:     Camera, Microphone, Storage
```

---

## 🎯 TIPS

1. **Keep USB connected** during build
2. **Don't unplug HP** until "Build successful" shows
3. **If slow**, close unnecessary apps
4. **For faster builds**, keep Android Studio running
5. **Rebuilding?** Takes only 30 seconds next time

---

## 📞 NEXT STEPS

After build successful:

1. **Test All Features**
   - Take photos
   - Record videos
   - Apply filters
   - Use gallery

2. **Report Issues**
   - Check logcat for errors
   - Share feedback

3. **Build Release APK** (for Play Store)
   ```
   Build → Generate Signed Bundle / APK
   ```

---

**SIAP UNTUK BUILD? IKUTI LANGKAH DI ATAS!** ✅

Jika ada pertanyaan atau error, kasih tahu dulu sebelum lanjut.
