# Vitals server (Windows)

.NET 8 tray app. Reads sensors with LibreHardwareMonitorLib and streams JSON over WebSocket (see ../docs/PROTOCOL.md).

Build single-file exe:

    dotnet publish -c Release -r win-x64 --self-contained true -p:PublishSingleFile=true -p:IncludeNativeLibrariesForSelfExtract=true

Runs as administrator (manifest) so CPU temps/voltages/fans work. Allow it through Windows Firewall
(private networks) on TCP 8765 and UDP 8766.
