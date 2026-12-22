<div align="center">

<img src="docs/logo.png" alt="logo" width="128" />

# Honda e Scanner

A lightweight Android OBD-II diagnostic and battery health monitoring tool tailored specifically for the **Honda e** electric vehicle.\
Connects via Bluetooth to read proprietary UDS parameters and real-time telemetry directly from the vehicle's onboard CAN bus.

[![Latest Release](https://img.shields.io/github/v/release/Heshtor/honda-e-scanner?color=blue&label=Latest%20Release&logo=github)](https://github.com/Heshtor/honda-e-scanner/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Heshtor/honda-e-scanner/total?color=blue&logo=github)](https://github.com/Heshtor/honda-e-scanner/releases)
[![License: EUPL v1.2](https://img.shields.io/badge/License-EUPL%20v1.2-blue.svg)](LICENSE)

</div>

---

## 📲 Download & Installation

👉 **[Direct Download: HondaEScanner.apk](https://github.com/Heshtor/honda-e-scanner/releases/latest/download/HondaEScanner.apk)**

### Installation Steps:
1. Tap the direct download link above to download `HondaEScanner.apk` onto your Android device.
2. Open the downloaded `.apk` file.
3. When prompted by Android, allow **"Install unknown apps"** to complete the installation.

---

## 📸 Screenshots

<div align="center">
<table>
  <tr>
    <th width="33%"><div align="center">Quick Overview</div></th>
    <th width="33%"><div align="center">Temperatures</div></th>
    <th width="33%"><div align="center">Battery SoH Test</div></th>
  </tr>
  <tr>
    <td width="33%"><img src="docs/screenshots/tab_overview.png" alt="Quick Overview" width="240" /></td>
    <td width="33%"><img src="docs/screenshots/tab_temps.png" alt="Temperatures" width="240" /></td>
    <td width="33%"><img src="docs/screenshots/tab_test_soh.png" alt="Battery SoH Test" width="240" /></td>
  </tr>
</table>
</div>

---

## ✨ Features

* **Swipeable Tabbed Dashboard & Inline Device Picker:** Opens straight into the dashboard with a top-bar dropdown to switch between paired Bluetooth adapters and *Honda e (Demo)*, 5 swipeable bottom tabs (*Overview*, *Battery*, *Temps*, *Power*, *Vehicle*) with preserved scroll positions, and one-tap *SoH Test* and *Settings* shortcuts.
* **Full 192-Cell Battery & Range:** Real-time SoC (dashboard display, internal BMS SoC, and min/max across all 192 cells), full 192-cell voltages, battery State of Health (SoH % and Ah), remaining usable energy (kWh), and dashboard range.
* **Power & Charging:** Live traction power (kW), BMS max discharge & regen power limits (kW), pack voltage (V), OBC DC-link & AC mains voltage (V), current (A), instant consumption (kWh/100 km), and automatic AC (Type 2) vs DC (CCS fast charging) detection with charging rate.
* **Temperatures & 12V Battery:** Traction battery temperatures across all 12 module sensors (Bank A + Bank B detail view), battery coolant loop temperature, ambient & cabin temperature, motor & inverter temperatures, OBC (A/B) & DC/AC charging pin temperatures, and 12V auxiliary battery BMS voltage & IBS SoC/current.
* **Vehicle Info, Maintenance & DTC Diagnostics:** Odometer (ODO), VIN readout, Maintenance Minder service interval countdowns (inspection, cabin filter, brake fluid, reduction gear oil), and one-tap UDS fault code (DTC) scan across all 10 Honda e ECUs.
* **Battery SoH Test Mode:** Real-world capacity measurement during driving (energy integration, ODO distance, live ΔSoC, and net capacity calculation vs 28.5 kWh nominal).
* **Smart Adaptive Polling:** Dynamic priority CAN scheduling ensuring high-rate energy integration during tests while safely polling secondary telemetry.
* **CAN Logger & Export:** Records raw CAN traffic with one-tap export and share via Android FileProvider.
* **Offline Demo Mode:** Built-in interactive simulation with synthetic Honda e telemetry and SoH drive test (no car needed).
* **In-App GitHub Update Checker:** Automatically checks GitHub Releases on startup (and on demand in Settings) and lets you download and install newer versions directly from the app.
* **Dual Theme & Languages:** Modern Dark & Light modes with full English and Czech support.

---

## 🔌 Requirements

* **Vehicle:** Honda e (2020+)
* **OBD-II Adapter:** Bluetooth OBD-II adapter supporting **ISO 15765-4 (CAN 29-bit, 500 kbaud)**.
  * *Tested and verified on:* **vLinker MC+ (Bluetooth)**.
* **Android Device:** Android 8.0 (API level 26) or higher with Bluetooth permission.

---

## 🛠️ Architecture & Technologies

* **Kotlin & Coroutines / Flow** – Modern 100% Kotlin codebase with structured concurrency and native Android Bluetooth Classic (RFCOMM/SPP) communication.
* **MVVM Architecture** – Clean separation of UI, ViewModels (`StateFlow` / `SharedFlow`), and data/protocol repositories.
* **[Jetpack Compose & Material 3](https://developer.android.com/compose)** (Apache License 2.0) – Declarative UI with adaptive Dark & Light themes.
* **[AndroidX Core, Lifecycle & SplashScreen](https://developer.android.com/jetpack/androidx)** (Apache License 2.0) – Single-Activity architecture, adaptive splash screen, and lifecycle-aware state collection.

---

## 📄 License & Author

* **Author:** Martin Hruboš ([@Heshtor](https://github.com/Heshtor))
* **Website:** [helicode.cz](https://helicode.cz)
* **License:** [European Union Public Licence (EUPL) v1.2](LICENSE)

The European Union Public Licence (EUPL) is a copyleft free and open-source software license created on the initiative of and approved by the European Commission in 23 official languages of the European Union. See the [LICENSE](LICENSE) file for the full legal text.
