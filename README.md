<div align="center">
  <img src="src/LogoGunadarma.jpg" alt="Universitas Gunadarma" width="140" />
  <h1>Pendaftaran Mahasiswa Asing — Universitas Gunadarma</h1>
  <p><strong>International Student Registration &amp; BPMN 2.0 Orchestration Platform</strong></p>

  <p>
    <a href="https://adoptium.net/"><img src="https://img.shields.io/badge/Java-21%20LTS-ED8B00?style=flat-square&logo=openjdk&logoColor=white" alt="Java 21 LTS" /></a>
    <a href="https://spring.io/projects/spring-boot"><img src="https://img.shields.io/badge/Spring%20Boot-3.5.16-6DB33F?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot 3.5.16" /></a>
    <a href="https://camunda.com/"><img src="https://img.shields.io/badge/Camunda-8.10.12%20RDBMS-FC5D0D?style=flat-square&logo=camunda&logoColor=white" alt="Camunda 8.10.12" /></a>
    <a href="https://www.postgresql.org/"><img src="https://img.shields.io/badge/PostgreSQL-18-336791?style=flat-square&logo=postgresql&logoColor=white" alt="PostgreSQL 18" /></a>
    <a href="https://github.com/TheKods/Mahasiswa-Asing-BPMN/actions/workflows/ci.yml"><img src="https://github.com/TheKods/Mahasiswa-Asing-BPMN/actions/workflows/ci.yml/badge.svg" alt="CI Status" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" alt="MIT License" /></a>
  </p>
</div>

---

## Ringkasan Proyek

Sistem **Pendaftaran Mahasiswa Asing Universitas Gunadarma** adalah platform manajemen pendaftaran mahasiswa internasional berbasis **BPMN 2.0** yang mengorkestrasi seluruh proses dari autentikasi akun, pengisian data & unggah dokumen imigrasi/sipil, verifikasi **KUI (Kantor Urusan Internasional)**, verifikasi **Bagian Pendaftaran**, hingga pembayaran dan penerbitan status akhir.

Proyek ini menggunakan arsitektur modern **Camunda 8.10 Unified SDK + RDBMS Secondary Storage** (tanpa Elasticsearch), sehingga ringan dijalankan baik **100% di Cloud (Railway)** maupun **100% lokal tanpa Docker (Camunda 8 Run / `c8run`)**.

---

## Live Deployment (Railway Cloud)

| Layanan | URL | Deskripsi |
| :--- | :--- | :--- |
| **Portal Workflow & BPMN Viewer** | https://mahasiswa-asing-app-production.up.railway.app/workflow | Dashboard utama, KPI, mulai proses, & viewer `bpmn-js` interaktif |
| **Analytics Dashboard** | https://mahasiswa-asing-app-production.up.railway.app/dashboard | Grafik statistik pendaftaran per bulan, status, & negara asal |
| **Camunda 8.10 Tasklist** | https://camunda-production-f61d574c.up.railway.app/tasklist | Antarmuka pengisian 10 Camunda Forms dengan SLA & prioritas |
| **Camunda 8.10 Operate** | https://camunda-production-f61d574c.up.railway.app/operate | Monitoring real-time instance proses BPMN 2.0 |

---

## Fitur Utama

- **Portal Admissions Modern & Interactive BPMN 2.0 Viewer**: Dilengkapi KPI real-time, live health badge Camunda 8.10, pencarian & filter status, progress bar 5 tahap, modal *Mulai Pendaftaran Baru*, serta penampil diagram **`bpmn-js`** interaktif (zoom, pan, highlight per flow).
- **Orkestrasi BPMN 2.0 Penuh (Camunda 8.10)**:
  - **10 / 10 Camunda Forms** terpasang aktif pada seluruh User Task.
  - **11 / 11 `@JobWorker` Spring Boot** tersinkronisasi langsung dengan PostgreSQL (`PendaftaranRepository`).
  - **BPMN Error Boundary Events** (`EMAIL_VERIFICATION_FAILED`, `ACCOUNT_VALIDATION_FAILED`) yang mengarahkan ke User Task perbaikan data (bebas *infinite loop*).
  - **Loop Revisi Pembayaran**: Jika bukti bayar ditolak, sistem mengirim notifikasi penolakan dan mengembalikan alur ke tahap *Unggah Bukti Bayar*.
  - **SLA Due Date & Priority**: Tenggat waktu FEEL dinamis (`P2D`–`P7D`) dan prioritas antrean (`60`–`80`) di Camunda Tasklist.
- **Tanpa Elasticsearch & Tanpa Wajib Docker**: Menggunakan **Camunda 8.10 RDBMS Secondary Storage** (PostgreSQL di Cloud / H2 di lokal via `c8run`).
- **Observability & OpenAPI**: Spring Boot Actuator, Prometheus metrics (`/actuator/prometheus`), JSON structured logging (`logstash-logback-encoder 9.0`), dan Swagger UI (`/swagger-ui.html`).

---

## Arsitektur Sistem

```mermaid
flowchart LR
    U["Browser (Mahasiswa / KUI / Admin)"] --> APP["Spring Boot 3.5.16 (Java 21)<br/>Portal UI + bpmn-js + 11 Job Workers"]
    APP <-->|"gRPC :26500 & REST :8080"| C8["Camunda 8.10 Orchestration Cluster<br/>(Zeebe + Operate + Tasklist + RDBMS Exporter)"]
    APP -->|"Spring Data JPA"| PG[("PostgreSQL 18<br/>(atau H2 di Lokal)")]
    C8 -->|"RDBMS Secondary Storage"| PG
```

### Alur Proses BPMN (`Pendaftaran_Mahasiswa_Asing`)

| Tahap | Aktor / Lane | Form & Service Task Utama | SLA & Prioritas |
| :--- | :--- | :--- | :--- |
| **Flow 1 — Autentikasi Akun** | Calon Mahasiswa | `form-pilihan-awal`, `form-data-akun`, `Verifikasi-Email`, `Periksa_Informasi_Akun` (dengan Error Boundary) | — |
| **Flow 2 — Pendaftaran & Dokumen** | Calon Mahasiswa | `form-pendaftaran`, `form-dokumen-imigrasi`, `form-dokumen-sipil-polisi` | SLA 7 Hari (P60) |
| **Flow 3 — Verifikasi KUI** | KUI | `form-login-admin`, `form-pemeriksaan-kui`, `Data_dikirim_ke_database` | SLA 3 Hari (P80) |
| **Flow 4 — Verifikasi Pendaftaran** | Bagian Pendaftaran | `form-login-admin`, `form-pemeriksaan-pendaftaran`, `proses-verifikasi-mahasiswa`, Gateway *Beasiswa vs Reguler* | SLA 3 Hari (P75) |
| **Pembayaran & Penyelesaian** | Mahasiswa & Admissions | `create-payment-document` (VA), `form-unggah-pembayaran`, `form-verifikasi-pembayaran`, loop revisi bila ditolak, `send-status-notification` | Unggah 5 Hari (P70) · Verifikasi 2 Hari (P80) |

---

## Cara Menjalankan

### Opsi 1 — 100% Lokal Tanpa Docker (Camunda 8.10 Run)
Prasyarat: **JDK 21**, **Maven 3.9+**, dan **Camunda 8.10 Run (`c8run`)**.

```powershell
# 1. Jalankan Camunda 8.10 Run (port 8088, embedded H2, tanpa Docker & Elasticsearch)
c8run.exe start --config c8run-application.yaml

# 2. Jalankan test & aplikasi Spring Boot (default H2 file ./storage/mahasiswa-asing-db)
mvn test
mvn spring-boot:run
```
Buka **`http://localhost:8080/workflow`** (Tasklist di `http://localhost:8088/tasklist`, Operate di `http://localhost:8088/operate`).

### Opsi 2 — Docker Compose (3 Container Modern, Tanpa Elasticsearch)
```bash
docker compose up -d --build
```
Menjalankan `mahasiswa-asing-app` (`:8080`), `postgres:17-alpine` (`:5432`), dan `camunda/camunda:8.10.12` (`:8088`, `:26500`).

### Opsi 3 — Deploy Cloud (Railway / Camunda 8 SaaS)
- **Railway (All-in-One)**: Hubungkan repo GitHub ini ke Railway (`railway.json` & `Dockerfile` sudah siap), tambahkan service PostgreSQL dan `camunda/camunda:8.10.12`.
- **Camunda 8 SaaS**: Set `CAMUNDA_CLIENT_MODE=saas` beserta `CAMUNDA_CLIENT_CLOUD_CLUSTER_ID`, `CAMUNDA_CLIENT_CLOUD_REGION`, `CAMUNDA_CLIENT_AUTH_CLIENT_ID`, dan `CAMUNDA_CLIENT_AUTH_CLIENT_SECRET`.

---

## Variabel Lingkungan Utama

| Variabel | Default Lokal | Deskripsi |
| :--- | :--- | :--- |
| `PORT` | `8080` | Port HTTP Spring Boot |
| `SPRING_DATASOURCE_URL` | `jdbc:h2:file:./storage/mahasiswa-asing-db` | JDBC URL database (PostgreSQL untuk produksi) |
| `SPRING_DATASOURCE_USERNAME` / `PASSWORD` | `sa` / *(kosong)* | Kredensial database |
| `H2_CONSOLE_ENABLED` | `true` | Set `false` di produksi |
| `CAMUNDA_CLIENT_MODE` | `self-managed` | `self-managed` atau `saas` |
| `CAMUNDA_CLIENT_GRPC_ADDRESS` | `http://127.0.0.1:26500` | Alamat gRPC Zeebe/Camunda |
| `CAMUNDA_CLIENT_REST_ADDRESS` | `http://127.0.0.1:8088` | Alamat REST Camunda 8.10 |
| `CAMUNDA_PUBLIC_URL` | `http://127.0.0.1:8088` | URL publik Tasklist & Operate untuk tombol di UI |
| `SPRING_MAIL_HOST` / `PORT` | `localhost` / `587` | Server SMTP untuk notifikasi email |
| `GOOGLE_CLIENT_ID` / `MICROSOFT_CLIENT_ID` | `disabled` | Kredensial OAuth2 SSO (opsional) |

---

## Struktur Proyek

```text
├── .github/workflows/ci.yml       # CI/CD GitHub Actions (JDK 21 Temurin + Anchore Security Scan)
├── c8run-application.yaml         # Konfigurasi Camunda 8.10 Run lokal (RDBMS/H2)
├── docker-compose.yml             # Stack opsional 3 container (App + Postgres + Camunda 8.10)
├── Dockerfile                     # Multi-stage Maven 3.9 + Eclipse Temurin 21 JRE Alpine
├── railway.json                   # Konfigurasi deploy Railway + healthcheck liveness
├── pom.xml                        # Spring Boot 3.5.16 + Camunda 8.10.12 Unified Starter
└── src/
    ├── main/java/io/university/gunadarma/
    │   ├── config/                # CamundaConfig (@Deployment), Security, Health, Swagger, Metrics
    │   ├── controller/            # WorkflowController, HomeController, Login, MFA, Dashboard API
    │   ├── entity/ & repository/  # Entitas JPA & PendaftaranRepository
    │   ├── service/               # DashboardService, EmailService, MfaService
    │   └── worker/                # RegistrationWorker (11 @JobWorker Camunda 8.10)
    ├── main/resources/
    │   ├── application.yml        # Konfigurasi Spring Boot, Datasource, & Camunda 8.10
    │   ├── bpmn/                  # pendaftaran-mahasiswa-asing-gunadarma.bpmn (BPMN 2.0 / 8.10)
    │   ├── forms/                 # 10 Camunda Forms (.form)
    │   └── templates/             # workflow.html (UI + bpmn-js), dashboard.html, login.html, mfa.html
    └── test/java/                 # RegistrationWorkerTest (JUnit 5 + Mockito)
```

---

## Keamanan & Lisensi

- Baca panduan keamanan & checklist hardening produksi di [SECURITY.md](SECURITY.md).
- Panduan kontribusi tersedia di [CONTRIBUTING.md](CONTRIBUTING.md).
- Proyek ini dirilis di bawah lisensi **MIT** — lihat [LICENSE](LICENSE).
