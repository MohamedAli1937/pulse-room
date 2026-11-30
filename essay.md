# Mohamed Ali Ben Belghith — Pulse Room

I'm Mohamed Ali Ben Belghith, a third-year Software Engineering student at INSAT in Tunisia. I started programming out of curiosity about how applications communicate over networks, and I now focus on cross-platform development, networking, and AI. My main languages are Kotlin, Java, and Python. Through internships at CrisisCognition, Tunsa, and TaisNextGen, I gained practical experience connecting academic foundations with real-world engineering.

For this contest I built Pulse Room, a live classroom feedback app for Android and Desktop. In many lectures, students hesitate to raise a hand when they are lost, so teachers only find out at the exam. Pulse Room makes feedback one tap: Got it, Unsure or Lost, with no accounts and random nicknames. The teacher sees the class mood live, topic by topic, and afterwards gets a report that accounts for presence: late arrivals, early leavers, and how quickly lost students recovered. Lessons stay on the teacher's device and can be exported as Markdown or a printable HTML report.

I chose Kotlin Multiplatform so both platforms share one codebase: the room rules, protocol, statistics, exports and every screen, built with Compose Multiplatform. The expect/actual mechanism covers only what truly differs: file storage, locking, date formatting and UDP discovery. Networking uses Ktor (a WebSocket client, an embedded server for local Wi-Fi rooms, and a relay for online rooms), coroutines with Flow, and kotlinx.serialization. The relay runs on an Orange Pi 5 Max, and a built-in demo plays a full lesson with 24 simulated students. A recorded demo is available at https://youtu.be/I5mAAkybVsA.

The hardest part was keeping presence, cooldowns and reconnection consistent across local and relay connections. I solved it with one transport-independent LessonHost, tested with a fake transport and an injected clock.

I used AI coding assistants throughout development to draft code, tests and documentation. I chose the product direction, integrated and debugged the result on the target platforms, and reviewed and tested everything in the repository.
