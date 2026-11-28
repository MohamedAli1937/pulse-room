# Networking

## Ports

The port constants and their values live in
[communication](../protocol/communication.md#ports). This page covers the network requirements
around them.

## Local rooms (LAN)

See [topology 1](../architecture/overview.md#1-local-room-desktop-teacher-same-wi-fi) for the component diagram. Requirements:

- Teacher and students on the same network (same subnet or routed LAN).
- The host machine's firewall allows inbound TCP on the chosen port and inbound UDP on the matching discovery port.
- Client isolation / AP isolation is disabled. Many school and guest Wi-Fi networks enable it; in that case use an online room.
- Broadcast traffic is allowed for discovery. If it is blocked, students can still join by typing the address shown under **Connection address**, or by scanning the QR code.

### Address selection

`desktopApp/.../Network.kt` enumerates IPv4 interfaces and:

- skips loopback, link-local, and virtual adapters (VMware, VirtualBox, Hyper-V, WSL, Docker, Bluetooth, TAP, WireGuard, Tailscale, ZeroTier);
- ranks `192.168.*` first, then `10.*`, then `172.*`, then everything else.

The join link embeds up to three addresses, so a laptop with Wi-Fi and Ethernet offers both.

### Discovery

Students broadcast the text `PULSE?` to the discovery ports. A Desktop host replies
`PULSE!<port>` from the same socket. The client then connects to `ws://<sender-ip>:<port>/ws`.

Discovery is best-effort: it listens for 1.5 seconds and silently ignores networks that block
broadcast.

## Online rooms (relay)

See [topology 2](../architecture/overview.md#2-online-room-android-or-desktop-teacher).

- Both sides only need outbound TCP 443; no inbound ports on teacher or student devices.
- TLS is terminated by the relay's reverse proxy (Caddy, nginx, or Tailscale Funnel).
- The relay must see the real client IP for rate limiting; keep `X-Forwarded-For`.

## Hybrid rooms

See [topology 3](../architecture/overview.md#3-hybrid-room-desktop-teacher). A custom relay is set
with `PULSE_RELAY_URL`; see [relay URL](../development/setup.md#relay-url).

## Android specifics

- The Android app is a teacher client only for online rooms; it does not host a LAN server.
- `android:usesCleartextTraffic="true"` allows `ws://` LAN rooms and local relay development.
- QR scanning requires the Google Code Scanner module, which may download a small model on first
  use.

## Firewall examples

### Windows (local room)

Allow the Desktop app (or Java) on private networks when prompted. Manual rule:

```powershell
New-NetFirewallRule -DisplayName "Pulse Room" -Direction Inbound -Profile Private `
  -Protocol TCP -LocalPort 8765,9265,7865,11265,21265 -Action Allow
New-NetFirewallRule -DisplayName "Pulse Room discovery" -Direction Inbound -Profile Private `
  -Protocol UDP -LocalPort 8766,9266,7866,11266,21266 -Action Allow
```

### Linux

```bash
# The host falls back through all five ports, so open all of them
sudo ufw allow 8765,9265,7865,11265,21265/tcp
sudo ufw allow 8766,9266,7866,11266,21266/udp
```

## Troubleshooting

| Symptom | Likely cause | Fix |
|---|---|---|
| Student finds no room | Different network, AP isolation, firewall | Same Wi-Fi, disable isolation, allow ports, enter address manually |
| QR join fails but code works | QR contains a stale/non-routable address | Use the current **Connection address** |
| Online room cannot connect | Relay URL, TLS, or proxy | Check `/health`, certificate, WebSocket upgrade headers |
| Students disconnect repeatedly | Relay restart or proxy timeout | Keep the relay running; raise proxy read timeout |
| Room code rejected | Host not registered yet | Wait for "Online: connected" before sharing the code |
