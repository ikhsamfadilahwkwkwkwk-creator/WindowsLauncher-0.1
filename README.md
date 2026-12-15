# Soft Launcher

Launcher Android landscape ala Windows (Kotlin + Jetpack Compose, Material 3) dengan semua sudut membulat (squircle/pill).

## Fitur
- Taskbar mengambang: tombol Start/UI Studio, app pin, pencarian, tray (Wi-Fi, Bluetooth, brightness, volume, rotasi)
- Home grid rata kanan, drag & drop, menu long-press, kunci layout
- Drawer semua app dari tepi kanan
- Skin: Acrylic, Retro, Flat; slider radius sudut, margin, opacity, ukuran ikon, grid
- Backup/restore layout lewat JSON di clipboard

## Build
**Di GitHub:** tab *Actions* -> *Build APK* -> *Run workflow*, lalu download artifact `SoftLauncher-debug`.

**Di AndroidIDE:** buka folder proyek lalu Build.

Setelah install, tekan Home dan pilih *Soft Launcher* sebagai launcher default.

## Catatan
- Brightness/Rotasi butuh izin "Modify system settings".
- Wi-Fi/Bluetooth membuka panel sistem (Android tidak mengizinkan toggle langsung).
