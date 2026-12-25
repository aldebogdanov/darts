#!/usr/bin/env bash
# Installs the darts shared-store API on the VPS.
# Usage: sudo bash deploy-darts.sh [path-to-darts-server-binary]
set -euo pipefail

HOST="darts.michelada.uno"
PORT="8097"
SERVICE="darts-server"
INSTALL_DIR="/opt/darts"
DATA_DIR="/var/lib/darts"
CADDY_CONFIG="/etc/caddy/caddy_config"

BIN_SRC="${1:-$(dirname "$0")/darts-server-linux-amd64}"

if [[ $EUID -ne 0 ]]; then
    echo "run me with sudo" >&2
    exit 1
fi
if [[ ! -f "$BIN_SRC" ]]; then
    echo "binary not found: $BIN_SRC" >&2
    exit 1
fi

echo "==> installing binary"
install -d -m 755 "$INSTALL_DIR"
install -m 755 "$BIN_SRC" "$INSTALL_DIR/darts-server"

echo "==> writing systemd unit"
cat > "/etc/systemd/system/$SERVICE.service" <<EOF
[Unit]
Description=Darts shared store API
After=network-online.target
Wants=network-online.target

[Service]
DynamicUser=yes
StateDirectory=darts
Environment=ADDR=127.0.0.1:$PORT
Environment=DATA_DIR=$DATA_DIR
ExecStart=$INSTALL_DIR/darts-server
Restart=on-failure
RestartSec=3
NoNewPrivileges=yes
ProtectSystem=strict
ProtectHome=yes
PrivateTmp=yes

[Install]
WantedBy=multi-user.target
EOF

systemctl daemon-reload
systemctl enable --now "$SERVICE"
systemctl restart "$SERVICE"

echo "==> adding Caddy vhost"
if ! grep -q "$HOST" "$CADDY_CONFIG"; then
    cat >> "$CADDY_CONFIG" <<EOF

$HOST:4444 {
	log {
		output file /var/log/caddy/access-$HOST:4444.log
	}
	reverse_proxy 127.0.0.1:$PORT
}
EOF
fi

echo "==> reloading Caddy"
curl -fsS -X POST http://127.0.0.1:2019/load \
    -H 'Content-Type: text/caddyfile' \
    --data-binary @"$CADDY_CONFIG" >/dev/null

sleep 1
echo "==> local health"
curl -fsS "http://127.0.0.1:$PORT/api/health" && echo

echo "==> public health (waiting up to 90s for DNS/TLS)"
for _ in $(seq 1 18); do
    if curl -fsS --max-time 5 "https://$HOST/api/health" >/dev/null 2>&1; then
        echo "ok: https://$HOST/api/health"
        exit 0
    fi
    sleep 5
done

echo "warn: https://$HOST is not answering yet."
echo "      check that the DNS A record darts.michelada.uno -> 37.205.14.7 exists,"
echo "      then rerun: sudo bash $0 $BIN_SRC"
exit 2
