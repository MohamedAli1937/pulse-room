# Relay Deployment

## 1. Build

```bash
./gradlew :relay:distZip
```

Upload `relay/build/distributions/relay-<version>.zip` to the server and unzip it:

```bash
unzip relay-*.zip -d /opt/pulse-relay
```

The archive contains `bin/relay` (Unix) and `bin/relay.bat` (Windows) plus all dependencies.

## 2. Run as a service (systemd)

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
WorkingDirectory=/opt/pulse-relay
Environment=PORT=8787
Environment=BIND=127.0.0.1
ExecStart=/opt/pulse-relay/bin/relay
Restart=on-failure
RestartSec=3
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=strict
ProtectHome=true

[Install]
WantedBy=multi-user.target
```

Bind to `127.0.0.1` when a reverse proxy terminates TLS; bind to `0.0.0.0` only when the relay is
directly exposed (not recommended).

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now pulse-relay
curl http://127.0.0.1:8787/health
```

## 3. TLS reverse proxy

Students and teachers connect with `wss://`, so the proxy must support WebSocket upgrades.

### Caddy

```caddyfile
relay.example.com {
    reverse_proxy 127.0.0.1:8787
}
```

Caddy obtains certificates automatically and proxies WebSockets without extra configuration.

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

The default URL (`wss://pulse-relay.tail3e79c9.ts.net`) is a Tailscale Funnel endpoint:

```bash
tailscale funnel --bg 8787
```

This terminates TLS and exposes the relay publicly. Use it for a personal or small deployment; the
URL becomes the value of `DEFAULT_RELAY_URL` or `PULSE_RELAY_URL`.

## 4. Verify

```bash
curl https://relay.example.com/health
```

Then create an online room from the Android app (or a Desktop hybrid room with
`PULSE_RELAY_URL=wss://relay.example.com`) and join from a second device.

## 5. Operational notes

- **In-memory only.** Restarting the relay drops every room; students must rejoin.
- **Single instance.** Rooms live in one process. Running multiple replicas requires sticky routing
  by room code, which is not implemented.
- **No persistence or logging of answers.** The relay only forwards opaque payloads.
- **Resource usage** is modest: one coroutine per connection and an unlimited channel per socket.
  The limits cap rooms and connections per IP.
- **Timeouts.** Ping every 20 s, 40 s timeout; proxies should allow long-lived connections
  (`proxy_read_timeout`).
- **Health checks.** Point your uptime monitor at `/health`.

## 6. Updating

```bash
sudo systemctl stop pulse-relay
unzip -o relay-<new>.zip -d /opt/pulse-relay
sudo systemctl start pulse-relay
```

There is no schema or state to migrate.
