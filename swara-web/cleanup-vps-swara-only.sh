#!/usr/bin/env bash
set -e
echo "=== Membersihkan layanan & folder lama non-Swara di VPS ==="

# 1. Hentikan & nonaktifkan layanan lama non-Swara (jika ada)
for svc in swaraplay cinestream swaraplay-web cinestream-web; do
  systemctl stop "$svc" >/dev/null 2>&1 || true
  systemctl disable "$svc" >/dev/null 2>&1 || true
  rm -f "/etc/systemd/system/${svc}.service" >/dev/null 2>&1 || true
done
if command -v pm2 >/dev/null 2>&1; then
  pm2 delete swaraplay cinestream >/dev/null 2>&1 || true
  pm2 save >/dev/null 2>&1 || true
fi
systemctl daemon-reload >/dev/null 2>&1 || true

# 2. Hapus folder proyek lama non-Swara & ZIP build lama di /root (AMAN: tidak menyentuh /opt/swara-jam data akun & SSL)
rm -rf /root/SwaraPlay-new /root/cinestream_v11_5 /root/swaraplay /root/swaraplay_v11_2 /root/SwaraPlay* /root/cinestream* 2>/dev/null || true
find /root -maxdepth 1 -type f -name "Swara-*.zip" ! -name "Swara-v1.3.1*.zip" -delete 2>/dev/null || true

# 3. Bersihkan cache apt & journal log berlebih
apt-get autoremove -y >/dev/null 2>&1 || true
apt-get clean >/dev/null 2>&1 || true
journalctl --vacuum-time=7d >/dev/null 2>&1 || true

echo "=== Sisa ruang penyimpanan VPS setelah pembersihan (khusus Swara) ==="
df -h /
ls -la /root/
