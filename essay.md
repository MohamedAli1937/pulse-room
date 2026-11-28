# Mohamed Ali Ben Belghith — Pulse Room

I'm Mohamed Ali Ben Belghith, a third-year Software Engineering student at INSAT in Tunisia. I started programming out of curiosity about how apps and networks work together, and I focus on AI, networking, and cross-platform development. Alongside my studies, I gained practical experience through internships at **CrisisCognition**, **Tunsa**, and **TaisNextGen**, connecting academic foundations with production engineering.

Across university and personal projects, I have worked with Kotlin, Java, Python, mobile, and backend services, building networked tools and user-facing applications.

For the Kotlin Multiplatform Contest, I built **Pulse Room**, a live classroom feedback app for Android and Desktop. In many lectures, teachers cannot tell who is lost until an exam, because students hesitate to raise their hands. Pulse Room makes feedback one tap : **Got it**, **Unsure**, or **Lost** with no accounts and random nicknames. Teachers track live counts and a stacked mood timeline per topic, then review presence-aware recovery reports, history, and Markdown/HTML exports.

I chose **Kotlin Multiplatform** so both platforms share one codebase for room rules, protocol, statistics, exports, and the **Compose Multiplatform** UI, while `expect`/`actual` handles file storage, locking, date formatting, and UDP discovery. Networking uses **Ktor** (client WebSockets and an embedded CIO LAN server), **Coroutines/Flow**, and **kotlinx.serialization**, plus a Ktor relay hosted on an Orange Pi 5 Max via Tailscale for online rooms and a 24-student demo mode. The hardest part was keeping presence, cooldowns, and reconnection consistent across local Wi-Fi and relay transports.

I used AI coding assistants to accelerate parts of the UI and documentation, and personally reviewed, adjusted, and tested the final application.
