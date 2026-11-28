# Relay Setup & Deployment

The relay is a small Ktor CIO server that forwards messages between an online teacher and their students. It keeps rooms in memory and stores nothing.

## Run locally

```bash
./gradlew :relay:run
```

Defaults: port `8787` (`PORT`), bind `0.0.0.0` (`BIND`), health check `GET /health` → `ok`.

```bash
PORT=9000 BIND=127.0.0.1 ./gradlew :relay:run
curl http://localhost:8787/health
```

### Point an app at a local relay

- **Desktop (hybrid room):** set `PULSE_RELAY_URL=ws://localhost:8787` before launching.
- **Android:** the teacher room uses `DEFAULT_RELAY_URL` from `RelayProtocol.kt`. To use a local relay during development, change that constant or run a TLS proxy in front of the relay.
- **Students:** under **Advanced** on the join screen, enter the relay base URL (for example `ws://192.168.1.20:8787`). The app appends `/join/<code>`.

Local development uses `ws://`; production should use `wss://` so student traffic is encrypted.

## How rooms work & limits

1. The teacher opens `/host` and sends `register` with the room code.
2. The relay stores `code → HostRoom` in a `ConcurrentHashMap` (re-registering from the same socket is allowed).
3. Students open `/join/<code>`; the relay attaches their channel to that room.
4. Host `to`/`all` frames are forwarded to student channels; student payloads come back as `from`.
5. When the host socket closes, the room is removed and all students are closed.

Per-IP and per-room limits are documented in [message types](../protocol/message-types.md#relay-limits) and defined as constants at the top of `relay/src/main/kotlin/org/medali/pulseroom/relay/Main.kt`.

## Build & install in production

```bash
./gradlew :relay:distZip
```

Upload `relay/build/distributions/relay-<version>.zip` to a host with Java 17+:

```bash
sudo useradd --system --no-create-home --shell /usr/sbin/nologin pulse
sudo mkdir -p /opt/pulse-relay
sudo unzip relay-<version>.zip -d /opt/pulse-relay
sudo ln -sfn /opt/pulse-relay/relay-<version> /opt/pulse-relay/current
```

### Systemd service

`/etc/systemd/system/pulse-relay.service`:

```ini
[Unit]
Description=Pulse Room relay
After=network-online.target
Wants=network-online.target

[Service]
Type=simple
User=pulse
Group=pulse
WorkingDirectory=/opt/pulse-relay/current
Environment=PORT=8787
Environment=BIND=127.0.0.1
ExecStart=/opt/pulse-relay/current/bin/relay
Restart=on-failure
RestartSec=3
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=strict
ProtectHome=true

[Install]
WantedBy=multi-user.target
```

Bind to `127.0.0.1` when a reverse proxy terminates TLS; bind to `0.0.0.0` only when the relay is directly exposed (not recommended).

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now pulse-relay
curl http://127.0.0.1:8787/health
```

## TLS reverse proxy

Students and teachers connect with `wss://`, so the proxy must support WebSocket upgrades.

### Caddy

```caddyfile
relay.example.com {
    reverse_proxy 127.0.0.1:8787
}
```

### nginx

```nginx
server {
    listen 443 ssl http2;
    server_name relay.example.com;

    ssl_certificate     /etc/letsencrypt/live/relay.example.com/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/relay.example.com/privkey.pem;

    location / {
        proxy_pass http://127.0.0.1:8787;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_read_timeout 3600s;
    }
}
```

The relay reads `X-Forwarded-For` when rate-limiting, so keep that header.

### Tailscale Funnel

The project's default relay currently runs on an **Orange Pi 5 Max** and is exposed publicly over
TLS using Tailscale Funnel (see [relay URL](../development/setup.md#relay-url)):

```bash
tailscale funnel --bg 8787
```

## Verify & operations

```bash
curl https://relay.example.com/health
```

- **In-memory & single instance:** Restarting the relay drops all rooms; teacher apps re-register within ~2 s and student apps reconnect automatically (see [reconnection](../protocol/communication.md#reconnection)).
- **Timeouts:** 20 s ping period, 40 s timeout; keep `proxy_read_timeout` high.
- **Updating:** Unzip the new archive into `/opt/pulse-relay`, stop `pulse-relay`, update the `current` symlink, and start the service again.
