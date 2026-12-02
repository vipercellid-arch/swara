#!/usr/bin/env bash
set -e
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# 1. Install/restart Swara Jam (Dengar Bersama BETA) relay on 127.0.0.1:3605 if Node.js is available
if command -v node >/dev/null 2>&1; then
  mkdir -p /opt/swara-jam
  cp -f "$SCRIPT_DIR/swara-jam-server.js" /opt/swara-jam/swara-jam-server.js
  cat >/etc/systemd/system/swara-jam.service <<'EOF'
[Unit]
Description=Swara Jam Listen Together Relay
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

# 2. Ensure Nginx proxies /swara-jam -> 127.0.0.1:3605 on swaraapp.my.id
NGINX_SITE="/etc/nginx/sites-available/swaraapp.my.id"
if [ -f "$NGINX_SITE" ] && ! grep -q "location /swara-jam" "$NGINX_SITE"; then
  python3 - << 'PYEOF' || true
p = "/etc/nginx/sites-available/swaraapp.my.id"
s = open(p).read()
block = """    location /swara-jam {
        proxy_pass http://127.0.0.1:3605;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }

    location / {"""
if "    location / {" in s:
    s = s.replace("    location / {", block, 1)
    open(p, "w").write(s)
PYEOF
  nginx -t >/dev/null 2>&1 && systemctl reload nginx >/dev/null 2>&1 || true
fi

echo "Swara Web & Swara Jam VPS sync complete."
