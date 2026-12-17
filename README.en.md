<div align="center">
  <img src="assets/tukangkilat-mark.png" alt="Tukang Kilat logo" width="120" />
  <h1>Tukang Kilat: Ahlinya rumah, siap membantu</h1>
  <p><b>A native Android app to book trusted home technicians:<br/>
  electricians, plumbers, and AC technicians, with transparent prices and live tracking.</b></p>

  <a href="https://github.com/nekonaru/tukangkilat/releases"><img src="https://img.shields.io/github/v/release/nekonaru/tukangkilat?style=flat-square&color=blue" alt="Release" /></a>
  <a href="https://github.com/nekonaru/tukangkilat/actions/workflows/ci.yml"><img src="https://github.com/nekonaru/tukangkilat/actions/workflows/ci.yml/badge.svg" alt="CI" /></a>
  <img src="https://img.shields.io/badge/Kotlin-2.3-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Platform" />
  <img src="https://img.shields.io/badge/License-MIT-green?style=flat-square" alt="License" />
  <img src="https://img.shields.io/badge/Status-Active-brightgreen?style=flat-square" alt="Status" />
</div>

<br />

**English** | [Bahasa Indonesia](README.md)

> [!NOTE]
> Tukang Kilat is a college final project (tugas akhir) and is distributed as a sideloaded APK, not via the Play Store. All payment flows run on a built-in simulator; no real money is involved.

---

## Table of Contents

- [About](#about)
- [Screenshots](#screenshots)
- [Features](#features)
- [Requirements](#requirements)
- [Installation](#installation)
- [Usage](#usage)
- [Data Sources](#data-sources)
- [Project Structure](#project-structure)
- [Development](#development)
- [Testing](#testing)
- [Continuous Integration](#continuous-integration)
- [FAQ](#faq)
- [Author](#author)
- [Disclaimer](#disclaimer)
- [License](#license)

---

## About

**Tukang Kilat** connects consumers with verified home technicians: electricians, plumbers, and AC technicians. Consumers see the price up front, track the technician live on the map, and get photo proof of the work before confirming and paying. Technicians get an orderly queue of jobs, proof of completed work, and a measurable reputation. Admins verify technicians and handle problem reports.

Since v2.0.0 the whole backend (Ktor, Exposed, H2 in PostgreSQL mode) runs inside the app process. Data lives in device storage. The app calls a local API on `127.0.0.1:8080`, so the demo needs no server, Docker or internet connection. Several phones can also share one database: run `start-lan-server.bat` on a laptop, open `/pair` in a browser, and scan the QR from the other phone. Each device on its own still has its own database, so moving data between them uses encrypted backup files (.tkbk).

> _"Bantuan datang ke rumah, dan datang cepat."_
>
> _"Help arrives at your door, and arrives fast."_

---

## Screenshots

Real screens from the app, grouped by role. The full set (23 screens) is in [`docs/screenshots`](docs/screenshots).

Interactive demo without installing the app: open [`docs/demo/index.html`](docs/demo/index.html) in a browser. Pick a role, click a screen, or use the arrow keys. A usable version (login, forms, search, map, chat, order flow) is in [`docs/demo/app.html`](docs/demo/app.html), and a live demo from an emulator or phone is in [`tools/phone-demo`](tools/phone-demo).

| Consumer | Technician | Admin |
|----------|------------|-------|
| ![Home](docs/screenshots/beranda-konsumen.png)<br/>Home: services and location | ![Technician home](docs/screenshots/beranda-tukang.png)<br/>Technician home: online, summary | ![Admin panel](docs/screenshots/panel-admin.png)<br/>Admin panel: daily numbers |
| ![Order form](docs/screenshots/formulir-pesanan.png)<br/>Order form: schedule and photos | ![Jobs](docs/screenshots/pekerjaan-tukang.png)<br/>Jobs: offers, scheduled, history | ![Services](docs/screenshots/admin-layanan.png)<br/>Services: search and edit |
| ![Order status](docs/screenshots/status-pesanan.png)<br/>Order status: map, ETA, timeline | ![Earnings](docs/screenshots/pendapatan-tukang.png)<br/>Earnings: balance and history | ![Reports](docs/screenshots/admin-laporan.png)<br/>Reports: open and closed |
| ![Orders](docs/screenshots/pesanan.png)<br/>Orders: active and history | ![Workbench](docs/screenshots/ruang-kerja.png)<br/>Workbench: schedule and portfolio | ![Verification](docs/screenshots/admin-verifikasi.png)<br/>Technician verification |
| ![Account](docs/screenshots/akun.png)<br/>Account: wallet, trust center | ![Chats](docs/screenshots/chat-tukang.png)<br/>Consumer chats | ![Promos](docs/screenshots/admin-promo.png)<br/>Promo codes |

---

## Features

### For consumers

| Feature | Description |
|---------|-------------|
| **Book in minutes** | From home screen to paid order in a few taps |
| **Transparent pricing** | Total = service fee + visit fee, visible before you pay |
| **Damage severity** | Light/Medium/Heavy scales the service fee (x1.0/x1.3/x1.6), shown in the price breakdown before you pay |
| **Held funds (escrow)** | Payment is held until the consumer signs and confirms the finished job; cancellations and refunds return the money to the wallet |
| **Wallet** | Top up your balance, pay orders from it, with cashback and automatic top-up per your settings |
| **PIN app lock** | Optional PIN locks the app when it is reopened |
| **Live tracking** | Real-time map with the technician's position, ETA, and timeline |
| **Proof of work** | Photo evidence and the technician's note shown before you confirm |
| **Ratings** | 1-5 stars, quick tags, and comment after the work is done |
| **Problem reports** | Request a revisit with 3 reasons and photo evidence |
| **PDF receipt** | Share a completed order's receipt as a PDF file using built-in Android APIs |
| **Promo codes** | Save money with `HEMAT25` (simulator demo) or promos created from the admin panel |
| **Chat** | Two-way chat with the technician, per order |
| **Notifications** | In-app history of order changes, offers and incoming messages |

### For technicians

| Feature | Description |
|---------|-------------|
| **Real-time offers** | Offers arrive with a 60-second countdown over WebSocket |
| **Online/offline toggle** | Only online technicians receive offers |
| **Skills and radius** | Set your skills (listrik, pipa, AC) and service radius |
| **Ordered job actions** | Depart, arrive, start work, finish with photo proof |
| **Earnings** | Per-job breakdown: fee, 15% platform commission, full visit fee |
| **Withdrawals** | Withdraw your earnings balance; withdrawals are recorded as a simulation |
| **Ratings and reviews** | Profile shows rating average and jobs completed, plus a list of reviews (stars, tags, comment, date) |

### For admins

| Feature | Description |
|---------|-------------|
| **Verify technicians** | Approve or reject registrations with KTP and selfie photos |
| **Problem reports** | View reports, schedule a revisit, or close them |
| **Payment simulation** | "Simulasikan berhasil/gagal" buttons for transfer and e-wallet demos |
| **Manage services** | Edit name, price, visit fee, and active status |
| **Manage promo codes** | Create, activate and deactivate promo codes from the admin panel |
| **Suspend accounts** | Suspend or re-activate technician and consumer accounts |
| **Encrypted backup** | Database export only through a passphrase backup (AES-GCM); restore only from encrypted backups |

---

## Requirements

| Dependency | Minimum Version | Notes |
|------------|-----------------|-------|
| **Android device or emulator** | Android 8.0 (API 26) | Runs the app |
| **JDK** | 21 | Required only to build from source |
| **Android SDK** | compileSdk 36 | Required only to build from source |
| **Docker with Docker Compose** | any recent version | Only for the standalone PostgreSQL backend, not needed to use the app |
| **Gradle** | 8.13 (wrapper included) | Required only to build from source |

> [!TIP]
> If you only want to use the app, you do not need the JDK, the Android SDK, or Docker. Download the APK from the [Releases](https://github.com/nekonaru/tukangkilat/releases) page instead.

### Never used a terminal? Start here

<details>
<summary><b>How to open a terminal on Windows</b></summary>

1. Press the **Windows** key, type `PowerShell`, then press **Enter**
2. A blue window opens. That is where you type commands
3. Every command in this guide is typed in that window, followed by **Enter**

</details>

---

## Installation

### Option A: Download the APK (easiest)

1. Open the [Releases](https://github.com/nekonaru/tukangkilat/releases) page
2. Download the APK attached to the latest release
3. Open it on your phone, allow installs from unknown sources if asked
4. Wait for the "Menyiapkan aplikasi..." screen to finish, then log in with a demo account below

> [!NOTE]
> Since v2.0.0 the backend runs inside the APK. Docker, PostgreSQL and a separate server are no longer needed to use the app. Data is stored on the device. **Atur alamat server** remains available only for development against a remote backend.

Demo accounts (seeded, passwords from `.env`; defaults shown for local development):

| Role | Username | Password |
|------|----------|----------|
| Consumer | `rina` | `rina12345` |
| Technician (verified) | `budi` | `budi12345` |
| Technician (verified) | `sari` | `sari12345` |
| Admin | `admin` | `admin12345` |

> [!IMPORTANT]
> These are demo credentials for the local backend only. Change `DEMO_*_PASSWORD` in `.env` before deploying anywhere real.

### Option B: Build from source (for development / to read or change the code)

#### 1. Get the project code

<details>
<summary><b>I have Git installed</b></summary>

1. Open a terminal and clone the repository:

   ```bash
   git clone https://github.com/nekonaru/tukangkilat.git
   cd tukangkilat
   ```

2. Copy the environment template and adjust if needed:

   ```bash
   cp .env.example .env
   ```

</details>

<details>
<summary><b>I don't have Git</b></summary>

1. Download the repository as a ZIP from the [code page](https://github.com/nekonaru/tukangkilat) and extract it
2. Open a terminal in the extracted folder
3. Copy the environment template: `cp .env.example .env`

</details>

#### 2. Start the backend

1. Start PostgreSQL:

   ```bash
   docker compose up -d db
   ```

2. Run the backend:

   ```bash
   ./gradlew :backend:run
   ```

   The backend applies migrations and seeds the demo accounts automatically when the database is empty. It serves on `http://localhost:8080`.

   On Windows you can skip Docker: `start-lan-server.bat` starts the same backend with a local H2 database.

#### 3. Build and run the Android app

1. Install the debug APK on a device or emulator:

   ```bash
   ./gradlew :app:installDebug
   ```

   Or build the APK only:

   ```bash
   ./gradlew :app:assembleDebug
   ```

2. Launch the app and log in with a demo account.

> [!IMPORTANT]
> The app `BASE_URL` defaults to `http://127.0.0.1:8080` (embedded backend). For a standalone backend on the host machine reached from the emulator, override to `10.0.2.2`: `./gradlew :app:assembleDebug -PbaseUrl=http://10.0.2.2:8080`.

---

## Usage

### First launch

1. Open the app. You land on the login screen
2. Log in with a demo account or register with **Daftar**
3. The app reads the role from the server and opens the right interface: consumer, technician, or admin

### Everyday use

- **Consumer:** choose a service, tell the problem, pick a schedule, pay (or choose cash), track the technician live, confirm the work, and rate it
- **Technician:** toggle Online, accept offers, Depart, Arrive, Start work, Finish with photo proof
- **Admin:** verify technicians, handle reports, and trigger payment simulation for transfer and e-wallet demos
- **Several phones:** run `start-lan-server.bat` on the laptop, open `/pair` in a browser, and scan the QR from each phone so they share one database

---

## Data Sources

| Purpose | Source |
|---------|--------|
| Map tiles | OpenStreetMap contributors, via osmdroid (no API key) |
| Service icons | Material Icons (built into the app) |
| Demo data | Seeded by the backend from `.env` (`DEMO_*_PASSWORD`) |

> [!NOTE]
> All operational data (users, orders, services, payments) lives in the embedded on-device H2 database in normal mode, or in local PostgreSQL (`docker compose`) in standalone backend mode. No third-party analytics, no telemetry.

---

## Project Structure

```
tukangkilat/
  app/             Android app: ui/consumer, ui/technician, ui/admin, data, di
  backend/         Ktor backend: routes, services, Exposed tables, Flyway migrations
  shared/          Shared Kotlin module: DTOs, enums, OrderStateMachine
  docker-compose.yml   PostgreSQL service
  docs/            PRD, ERD, state machine, design audit, deploy guides, screenshots
  assets/          Brand assets for documentation (README logo)
  scripts/         verify.sh (local CI gate)
  start-lan-server.bat   LAN server so several phones share one database
  tools/           Developer tools: phone-demo (mirror the screen to a browser)
  README.en.md     This file (English)
  README.md        Indonesian version
```

---

## Development

### Change the UI text or add a screen

1. Edit the composable under `app/src/main/kotlin/id/tukangkilat/app/ui/<role>/`
2. Follow the design tokens in `ui/theme/Color.kt`; do not hardcode colors
3. UI text stays in Bahasa Indonesia; code identifiers and comments stay in English

### Change an order rule

1. Edit `shared/src/main/kotlin/id/tukangkilat/shared/OrderStateMachine.kt` and keep the tables in `docs/PRD.md` and `docs/STATE_MACHINE.md` in sync
2. Update the unit tests in the same module
3. Run the backend integration tests: `./gradlew :backend:test`

### Add a database migration

1. Add a `V<next>__name.sql` file under `backend/src/main/resources/db/migration/`
2. Flyway applies it automatically on the next startup

> [!WARNING]
> Never edit a migration that has already been applied. Add a new one instead. Generated files under `build/` are rebuilt on every compile; do not edit them.

---

## Testing

```bash
./gradlew :shared:test :backend:test :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

| Check | Requirement |
|-------|-------------|
| Unit tests (`shared`) | All valid and invalid `OrderStateMachine` transitions, and price/promo calculation |
| Integration tests (`backend`) | Full flow: register, login, order, pay (simulation), offer accepted, technician actions, confirm, rate, RBAC, IDOR access checks |
| Unit tests (`app`) | WCAG contrast tests for the light and dark theme color tokens |
| Android build (`app`) | `assembleDebug` is green |
| Lint (`app`) | `lintDebug` reports no errors |

---

## Continuous Integration

| Workflow | Purpose |
|----------|---------|
| `ci.yml` | Backend and shared tests, Android debug build, gitleaks secret scan |

CI runs on pushes to `main`, on pull requests, and on `v*` tags.

---

## FAQ

<details>
<summary><b>Does this app use real payments?</b></summary>

No. All payments go through `SimulatorProvider`. An admin marks a demo transfer or e-wallet payment as successful or failed from the admin panel. Cash is handled by the technician at the doorstep.
</details>

<details>
<summary><b>Why is the same account possible on two phones?</b></summary>

Each device gets its own tokens. Refresh tokens are single-use and rotated; logging out revokes them. Sessions do not sync private data across devices beyond the shared account.
</details>

<details>
<summary><b>How do I unlock the demo accounts after too many failed logins?</b></summary>

Wait 5 minutes, or reseed the demo accounts: in embedded mode clear the app data in Android Settings and reopen the app; in standalone mode reset the local database (`docker compose down -v && docker compose up -d db`, then `./gradlew :backend:run`).
</details>

<details>
<summary><b>The app cannot reach the backend. What now?</b></summary>

Normal mode needs no server at all (embedded backend). For standalone mode: make sure the backend is running (`http://localhost:8080/health` answers `{"status":"ok"}`), the emulator uses `10.0.2.2` or a LAN IP via `-PbaseUrl=`, and the cleartext config in `app/src/main/res/xml/network_security_config.xml` covers it.
</details>

---

## Author

<div align="center">

| [![Nicolas Dwi Dharma](https://github.com/nekonaru.png?size=100)](https://github.com/nekonaru) |
|:---:|
| **[Nicolas Dwi Dharma](https://github.com/nekonaru)** |

</div>

---

## Disclaimer

Tukang Kilat is a college final project. It is not affiliated with any property or service company. All prices, services, and demo accounts are illustrative.

---

## License

Distributed under the **MIT License**. See [`LICENSE`](LICENSE) for more information.
