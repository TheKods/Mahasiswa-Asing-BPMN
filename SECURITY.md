# Security Policy

Proyek **Pendaftaran Mahasiswa Asing Universitas Gunadarma** memprioritaskan keamanan data pribadi calon mahasiswa (PII), kredensial sistem, serta integritas proses bisnis BPMN.

---

## Versi yang Didukung

| Versi | Stack Inti | Status Dukungan |
| :--- | :--- | :---: |
| `1.0.x` (Latest) | Java 21 LTS · Spring Boot `3.5.16` · Camunda `8.10.12` | Didukung Penuh |
| `< 1.0` | Java 17 · Legacy Zeebe SDK `8.7.x` | Tidak Didukung |

---

## Pelaporan Kerentanan (Responsible Disclosure)

Jika Anda menemukan celah keamanan, **jangan** membuat GitHub Issue publik. Laporkan secara privat melalui salah satu jalur berikut:

1. **GitHub Security Advisories** *(Direkomendasikan)*: Buka tab **Security → Advisories → Report a vulnerability** pada repositori `TheKods/Mahasiswa-Asing-BPMN`.
2. **Email Keamanan**: Kirim laporan ke **security@gunadarma.ac.id** dengan subjek `[SECURITY] Mahasiswa-Asing-BPMN`.

### Informasi yang Diharapkan dalam Laporan
- Deskripsi kerentanan dan komponen/endpoint yang terdampak.
- Langkah reproduksi (*proof of concept*) yang jelas dan minimal.
- Perkiraan dampak keamanan (mis. kebocoran PII, bypass autentikasi, injeksi).
- Rekomendasi perbaikan bila tersedia.

### Target SLA Penanganan (Mengacu CVSS v3.1)

| Tingkat Keparahan | Contoh Dampak | Konfirmasi Awal | Target Perbaikan |
| :--- | :--- | :--- | :--- |
| **Critical (9.0–10.0)** | Remote Code Execution, kebocoran database PII massal | <= 24 jam | <= 72 jam |
| **High (7.0–8.9)** | Authentication/Authorization bypass, akses ilegal Camunda API | <= 48 jam | <= 7 hari |
| **Medium (4.0–6.9)** | XSS, misconfig CSRF/CSP, kebocoran informasi terbatas | <= 5 hari kerja | <= 30 hari |
| **Low (0.1–3.9)** | Header hardening, minor info disclosure | <= 10 hari kerja | Rilis minor berikutnya |

---

## Kontrol Keamanan yang Diterapkan

- **Spring Security 6**: Proteksi CSRF (`CookieCsrfTokenRepository`), Content Security Policy (CSP), CORS terkonfigurasi, serta dukungan OAuth2 SSO (Google & Microsoft) dan MFA.
- **Pemisahan Kredensial**: Seluruh rahasia disuntikkan via environment variable (`.env`, `connector-secrets.txt`, dan file `.key`/`.pem` masuk `.gitignore`).
- **Automated Scanning di CI**: Pipeline `.github/workflows/ci.yml` menjalankan pemindaian kerentanan otomatis menggunakan **Anchore Scan Action** pada setiap push/PR, serta daftar pengecualian teraudit di `owasp-suppressions.xml`.
- **Komunikasi Internal Privat**: Di Railway Cloud, komunikasi Spring Boot ↔ Camunda 8.10 ↔ PostgreSQL berjalan melalui jaringan internal privat (`*.railway.internal`).

---

## Checklist Hardening Sebelum Produksi

> [!IMPORTANT]
> Beberapa pengaturan default saat ini disederhanakan untuk kemudahan demo & pengujian akademis. Sebelum digunakan untuk data mahasiswa asli di lingkungan produksi, **wajib** lakukan langkah berikut:

1. **Aktifkan Autentikasi Endpoint Aplikasi**: Di `OAuth2LoginConfig.java`, hapus `/workflow/**`, `/dashboard`, `/api/workflow/**`, `/api/dashboard/**`, dan `/h2-console/**` dari `permitAll()` dan wajibkan autentikasi berbasis peran (`ROLE_STUDENT`, `ROLE_KUI`, `ROLE_ADMIN`).
2. **Kunci Camunda 8.10 API & Webapp**: Set `CAMUNDA_SECURITY_AUTHENTICATION_UNPROTECTED_API=false`, `CAMUNDA_SECURITY_AUTHORIZATIONS_ENABLED=true`, dan aktifkan OIDC/Identity di Camunda 8.10.
3. **Matikan H2 Console & Swagger di Produksi**: Pastikan `H2_CONSOLE_ENABLED=false`, `springdoc.api-docs.enabled=false`, dan `springdoc.swagger-ui.enabled=false` pada environment produksi.
4. **Konfigurasi OAuth2 & SMTP Asli**: Isi `GOOGLE_CLIENT_ID`/`SECRET`, `MICROSOFT_CLIENT_ID`/`SECRET`, serta kredensial SMTP dengan App Password/TLS aktif.
5. **Perketat CSP & Bundle Aset Lokal**: Hapus `'unsafe-inline'`, `'unsafe-eval'`, dan CDN eksternal (`tailwindcss.com`, `unpkg.com`) dengan mem-bundle Tailwind CSS dan `bpmn-js` secara lokal.
6. **Gunakan PostgreSQL dengan TLS & Backup Terjadwal**: Jangan gunakan H2 file untuk produksi; aktifkan rotasi password database dan backup otomatis.

---

## Ruang Lingkup (Scope)

**Termasuk dalam cakupan**: kode sumber Spring Boot (`src/`), definisi BPMN & Camunda Forms (`src/main/resources/`), konfigurasi container & CI (`Dockerfile`, `docker-compose.yml`, `.github/workflows/`), serta mekanisme autentikasi/otorisasi.  
**Di luar cakupan**: serangan DDoS/volume-based terhadap infrastruktur Railway, rekayasa sosial, atau celah pada akun pihak ketiga milik pengguna.
