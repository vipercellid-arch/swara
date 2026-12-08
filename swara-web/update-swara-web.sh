#!/usr/bin/env bash
set -e
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# 1. Sync Swara Web & Web Admin (/opt/swara-web)
mkdir -p /opt/swara-web/web /opt/swara-web/assets
cp -f "$SCRIPT_DIR/server.py" /opt/swara-web/server.py
cp -rf "$SCRIPT_DIR/web/"* /opt/swara-web/web/
if [ -d "$SCRIPT_DIR/assets" ]; then
  cp -rf "$SCRIPT_DIR/assets/"* /opt/swara-web/assets/
fi
# Ensure admin email default is enabled if .env exists without SWARA_ADMIN_EMAIL
if [ -f /opt/swara-web/.env ] && ! grep -q "^SWARA_ADMIN_EMAIL=" /opt/swara-web/.env; then
  echo "SWARA_ADMIN_EMAIL=vipercell.id@gmail.com" >> /opt/swara-web/.env
fi
systemctl restart swara-web >/dev/null 2>&1 || true

# 2. Install/restart Swara Jam v3 (Dengar Bersama + Obrolan Umum + Titik Temu) on 127.0.0.1:3605
if command -v node >/dev/null 2>&1; then
  mkdir -p /opt/swara-jam
  cp -f "$SCRIPT_DIR/swara-jam-server.js" /opt/swara-jam/swara-jam-server.js
  cat >/etc/systemd/system/swara-jam.service <<'EOF'
[Unit]
Description=Swara Jam Listen Together v3 Relay
After=network.target

[Service]
Type=simple
ExecStart=/usr/bin/node /opt/swara-jam/swara-jam-server.js
Restart=always
RestartSec=3
Environment=SWARA_JAM_PORT=3605

[Install]
WantedBy=multi-user.target
EOF
  systemctl daemon-reload >/dev/null 2>&1 || true
  systemctl enable --now swara-jam >/dev/null 2>&1 || true
  systemctl restart swara-jam >/dev/null 2>&1 || true
fi

# 3. Ensure Nginx proxies /swara-jam and /jam -> 127.0.0.1:3605 on swaraapp.my.id
NGINX_SITE="/etc/nginx/sites-available/swaraapp.my.id"
if [ -f "$NGINX_SITE" ]; then
  python3 - << 'PYEOF' || true
p = "/etc/nginx/sites-available/swaraapp.my.id"
s = open(p).read()
changed = False
if "location /swara-jam" not in s and "    location / {" in s:
    block = """    location /swara-jam {
        proxy_pass http://127.0.0.1:3605;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_buffering off;
        proxy_cache off;
        proxy_read_timeout 3600s;
    }

    location / {"""
    s = s.replace("    location / {", block, 1)
    changed = True
if "location /jam/" not in s and "    location / {" in s:
    jblock = """    location /jam/ {
        proxy_pass http://127.0.0.1:3605;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }

    location / {"""
    s = s.replace("    location / {", jblock, 1)
    changed = True
if changed:
    open(p, "w").write(s)
PYEOF
  nginx -t >/dev/null 2>&1 && systemctl reload nginx >/dev/null 2>&1 || systemctl restart nginx >/dev/null 2>&1 || true
fi

echo "Swara Web, Web Admin (/admin), & Swara Jam v3 VPS sync complete."
