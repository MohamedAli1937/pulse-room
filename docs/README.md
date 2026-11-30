# Pulse Room documentation

Start with the [architecture overview](architecture/overview.md), then follow the section that matches what you are doing.

## Architecture (`docs/architecture/`)

- [Overview](architecture/overview.md): goals, topologies, layers, technology, non-goals
- [Project structure & modules](architecture/project-structure.md): repository tree, source sets, and file responsibilities
- [Data flow](architecture/data-flow.md): state, join, persistence, transports, demo, concurrency

## Protocol (`docs/protocol/`)

- [Communication](protocol/communication.md): endpoints, connection strategy, reconnection, security
- [Message types](protocol/message-types.md): wire types, rejection reasons, relay limits
- [Room lifecycle](protocol/room-lifecycle.md): join rules, topics, status updates, ending a lesson

## Development (`docs/development/`)

- [Setup & build](development/setup.md), [Testing](development/testing.md)
- [Coding conventions](development/coding-conventions.md)
- [Known issues](development/known-issues.md)

## Deployment (`docs/deployment/`)

- [Networking](deployment/networking.md): ports, firewalls, discovery, troubleshooting
- [Relay setup & deployment](deployment/relay.md): local run, systemd, TLS proxy, operations

## Decisions (`docs/decisions/`)

- [Index](decisions/README.md)
- [ADR-001: Kotlin Multiplatform with Compose for Android and Desktop](decisions/ADR-001-kotlin-multiplatform.md)

## Media & Essay

- [Demo video](https://youtu.be/I5mAAkybVsA) (3:32, local copy: `docs/assets/demo/demo.mp4`)
- `docs/assets/screenshots/`: UI screenshots referenced by the root [README](../README.md#demo--screenshots)
- [Author essay](../essay.md): background and project story
