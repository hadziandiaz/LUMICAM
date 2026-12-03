# capcut_cinematic

Bikin **draft CapCut baru** bergaya cinematic langsung dari skrip Python, tanpa harus klik-klik di timeline.

## Yang dihasilkan

- Letterbox hitam atas/bawah (rasio bisa diatur)
- Slow motion (`slow_motion_speed`)
- Transisi antar klip (memakai efek yang sudah ter-cache di CapCut kamu)
- Fade audio tiap klip
- Judul + subtitle teks
- Draft terdaftar otomatis di daftar proyek CapCut

## Cara pakai

1. **Tutup CapCut** dulu (skrip ini menolak jalan kalau CapCut masih terbuka).
2. Edit `config.json` sesuai kebutuhan:
   - `source_video`: path video sumber
   - `draft_name`: nama yang muncul di CapCut
   - `clip_start_seconds`: detik awal tiap potongan di video sumber
   - `title` / `subtitles`: teks yang muncul
   - `letterbox_ratio`: 0.115 ≈ baris hitam 12% tinggi layar
3. Jalankan:

```powershell
cd "C:\Users\User\Downloads\aroma-culture (7)\aroma-culture\capcut_cinematic"
py capcut_cinematic.py
```

4. Buka CapCut → draft dengan nama tersebut akan muncul → cek preview → **Export**.

## Catatan

- Skrip memakai draft lokal `0711` sebagai **referensi struktur JSON** CapCut 9.6. Kalau draft itu dihapus, skrip otomatis cari draft lain yang masih ada.
- `root_meta_info.json` dibackup otomatis menjadi `root_meta_info.json.bak_before_cinematic` sebelum dimodifikasi.
- Kalau hasil teks belum tampil di versi CapCut tertentu, buka draft lalu tekan sekali pada teks di timeline agar CapCut me-render ulang, atau sesuaikan skema `make_text_material()` di skrip.
- Render/export final masih dilakukan dari CapCut, bukan skrip ini.
