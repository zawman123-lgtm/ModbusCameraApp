# Modbus Camera App

Android application for monitoring Modbus TCP devices and viewing IP camera streams (RTSP).

## Features

- **Modbus TCP Client**: Connect to Modbus devices over Wi-Fi (port 502)
  - Read Holding Registers, Input Registers, Coils, Discrete Inputs
  - Write Single/Multiple Registers and Coils
  - Auto-reconnection with configurable retry
  - Configurable polling interval
  - Data scaling and units support

- **Camera Streaming**: View RTSP streams from IP cameras
  - ExoPlayer (Media3) for hardware-accelerated playback
  - Support for major brands: Hikvision, Dahua, Reolink, Amcrest, EZVIZ, TP-Link
  - Low-latency RTSP transport (TCP/UDP)
  - Custom controls overlay
  - Multi-camera support with switching

- **Modern UI**: Jetpack Compose with Material 3
  - Real-time dashboard with live values
  - Switch controls for coils
  - Sliders for analog registers
  - Camera grid view
  - Settings screens for configuration

## Architecture

```
app/
├── data/
│   ├── modbus/
│   │   ├── ModbusModels.kt        # Data models (Config, Points, Values)
│   │   ├── ModbusTcpClient.kt     # j2mod-based TCP client
│   │   └── ModbusRepository.kt    # Repository with polling & DataStore
│   └── camera/
│       ├── CameraModels.kt        # Camera config, PTZ, capabilities
│       ├── CameraSource.kt        # ExoPlayer RTSP source
│       └── CameraRepository.kt    # Multi-camera management
├── di/
│   └── AppModule.kt               # Hilt dependency injection
├── ui/
│   ├── main/
│   │   ├── MainActivity.kt        # Main screen with dashboard + camera
│   │   └── MainViewModel.kt       # Combined UI state
│   ├── modbus/
│   │   └── ModbusDashboard.kt     # Modbus points grid
│   ├── camera/
│   │   └── CameraPlayerView.kt    # ExoPlayer Compose wrapper
│   └── settings/
│       └── SettingsScreen.kt      # Modbus & Camera configuration
└── ModbusCameraApplication.kt     # Hilt Application class
```

## Tech Stack

| Component | Library |
|-----------|---------|
| Language | Kotlin |
| UI | Jetpack Compose (Material 3) |
| DI | Hilt |
| Modbus | j2mod 3.1.0 |
| Video | ExoPlayer / Media3 1.3.1 |
| Networking | OkHttp 4.12 |
| Serialization | Kotlinx Serialization |
| Preferences | DataStore |
| Async | Coroutines + Flow |

## Requirements

- Android Studio Koala (2024.1.1) or later
- JDK 17
- Android SDK 34 (compile), minSdk 24 (Android 7.0)
- Gradle 8.4+

## Building

1. Open the project in Android Studio
2. Let Gradle sync complete
3. Connect device or start emulator (API 24+)
4. Run `app` configuration

## Configuration

### Modbus Device
1. Open Settings → Modbus tab
2. Enter:
   - **IP Address**: Device IP (e.g., `192.168.1.100`)
   - **Port**: Usually `502`
   - **Slave ID**: Usually `1`
   - **Timeout**: Connection timeout in ms (default 5000)
3. Tap "Test Connection" then "Save"
4. Tap "Connect" on main screen

### Camera
1. Open Settings → Cameras tab
2. Tap "Add Camera"
3. Enter:
   - **Name**: Friendly name
   - **Brand**: Select from list (auto-fills RTSP path)
   - **IP Address**: Camera IP
   - **Port**: Usually `554`
   - **Channel**: Camera channel (default 1)
   - **Stream**: Main (high quality) or Sub (low bandwidth)
   - **Authentication**: Username/password if required
4. Preview RTSP URL is shown automatically
5. Tap "Save"
6. Select camera from dropdown on main screen

## Common RTSP URLs by Brand

| Brand | Main Stream | Sub Stream |
|-------|-------------|------------|
| Hikvision | `rtsp://ip:554/Streaming/Channels/101` | `rtsp://ip:554/Streaming/Channels/102` |
| Dahua | `rtsp://ip:554/cam/realmonitor?channel=1&subtype=0` | `subtype=1` |
| Reolink | `rtsp://ip:554/h264Preview_01_main` | `h264Preview_01_sub` |
| Amcrest | `rtsp://ip:554/cam/realmonitor?channel=1&subtype=0` | `subtype=1` |
| EZVIZ | `rtsp://ip:554/Streaming/Channels/101` | `Streaming/Channels/102` |
| TP-Link | `rtsp://ip:554/stream1` | `stream2` |

## Modbus Point Configuration

Default demo points are included. To customize:

1. Edit `ModbusRepository.defaultPoints()` or
2. Use the Points Editor (Settings → Modbus → Edit Points)

Each point needs:
- **Address**: 0-based register/coil address
- **Name**: Display name
- **Type**: Holding Register, Input Register, Coil, Discrete Input
- **Unit**: Display unit (°C, %, V, A, etc.)
- **Scale**: Multiply raw value (e.g., 0.1 for 1-decimal precision)
- **Offset**: Add after scaling
- **Read Only**: Disable write controls

## Permissions

- `INTERNET` - Network communication
- `ACCESS_NETWORK_STATE` - Check connectivity
- `ACCESS_WIFI_STATE` - Wi-Fi info
- `FOREGROUND_SERVICE` - Background camera playback
- `CAMERA` - If using phone camera (optional)

## Troubleshooting

### Modbus Connection Fails
- Verify IP, port, slave ID
- Check device firewall allows port 502
- Ensure device is on same network
- Try increasing timeout

### Camera Won't Play
- Verify RTSP URL in VLC first
- Check username/password
- Try TCP transport (Settings → Camera → Transport)
- Some cameras need specific paths - check manufacturer docs
- Ensure ExoPlayer has `media3-datasource-rtsp` dependency

### Build Errors
- Clean project: `Build → Clean Project`
- Invalidate caches: `File → Invalidate Caches`
- Check JDK 17 is selected in `File → Settings → Build → Gradle`

## License

MIT License - Feel free to use and modify.