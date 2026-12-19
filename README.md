# Vitals

Open-source PC hardware dashboard for Android. Your phone becomes a live gauge/OSD display for a Windows PC over local Wi-Fi.
Inspired by the idea (not the code or assets) of apps like Pulse Monitor. MIT licensed.

- `server/`  Windows tray app (.NET 8 + LibreHardwareMonitorLib, MPL-2.0 dependency) streaming JSON over WebSocket
- `android/` Kotlin + Jetpack Compose app: bento dashboard, per-core CPU, sensors tree, top processes, thermal alarms, landscape 4-column desk OSD, LAN auto-discovery, demo mode
- `docs/PROTOCOL.md` wire format
- `tools/` Python mock server + protocol check (`python tools/mock_server.py`, then `python tools/check_protocol.py`)

## Status
Written without access to a .NET or Android toolchain: **not yet compiled**. Expect a few compile fixes on first build.
The wire protocol itself is tested (mock server + checker). macOS/Linux server is not implemented.

## Build (CI)
Push to GitHub: Actions builds `VitalsServer.exe` and the debug APK as downloadable artifacts (.github/workflows/build.yml).

## Build (local)
Server (Windows): see server/README.md. Android: open `android/` in Android Studio (Ladybug+), let it sync, run.
Develop without a PC: `python tools/mock_server.py`, then connect the app to your computer's LAN IP (or use Demo mode).
