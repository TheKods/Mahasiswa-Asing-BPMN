package io.university.gunadarma.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import io.university.gunadarma.entity.Pendaftaran;
import io.university.gunadarma.repository.PendaftaranRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.regex.Pattern;

@Component
public class RegistrationWorker {

    private static final Logger LOG = LoggerFactory.getLogger(RegistrationWorker.class);
    private static final String VA_PREFIX = "8881";
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final PendaftaranRepository pendaftaranRepository;
    private final Random random = new Random();

    public RegistrationWorker(PendaftaranRepository pendaftaranRepository) {
        this.pendaftaranRepository = pendaftaranRepository;
    }

    @JobWorker(type = "create-payment-document")
    public Map<String, Object> handleCreatePaymentDocument(final ActivatedJob job) {
        LOG.info("Mengeksekusi 'create-payment-document' (job={})", job.getKey());
        Long id = upsertPendaftaran(job.getVariablesAsMap(), "MENUNGGU_PEMBAYARAN");
        return Map.of(
            "pendaftaranId", id,
            "paymentDocumentNumber", "DOC-" + System.currentTimeMillis(),
            "virtualAccountNumber", VA_PREFIX + String.format("%04d", random.nextInt(10000)),
            "paymentAmount", "1500000",
            "paymentStatus", "PENDING"
        );
    }

    @JobWorker(type = "proses-verifikasi-mahasiswa")
    public Map<String, Object> handleVerifyStudent(final ActivatedJob job) {
        LOG.info("Memproses verifikasi mahasiswa (job={})", job.getKey());
        Map<String, Object> vars = job.getVariablesAsMap();
        boolean verified = vars != null && !vars.isEmpty();
        String verifikasiData = firstNonBlank(stringVal(vars, "verifikasiData"), stringVal(vars, "radio_87717j"), "false");
        boolean isBeasiswa = "true".equalsIgnoreCase(verifikasiData);
        return Map.of(
            "verificationStatus", verified ? "VERIFIED" : "REJECTED",
            "verifikasiData", isBeasiswa ? "true" : "false",
            "registrationPath", isBeasiswa ? "BEASISWA" : "REGULER",
            "message", isBeasiswa ? "Verifikasi berhasil (Jalur Beasiswa)" : "Verifikasi berhasil (Jalur Reguler)"
        );
    }

    @JobWorker(type = "Verifikasi-Email", autoComplete = false)
    public void handleEmailVerification(final JobClient client, final ActivatedJob job) {
        LOG.info("Memverifikasi email (job={})", job.getKey());
        Map<String, Object> vars = job.getVariablesAsMap();
        String email = firstNonBlank(stringVal(vars, "email"), stringVal(vars, "emailToVerify"), "");
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            client.newThrowErrorCommand(job.getKey())
                .errorCode("EMAIL_VERIFICATION_FAILED")
                .errorMessage("Format email tidak valid atau kosong: " + email)
                .send()
                .join();
            return;
        }
        client.newCompleteCommand(job.getKey())
            .variables(Map.of(
                "emailVerificationStatus", "VERIFIED",
                "verificationToken", "TOKEN-" + System.currentTimeMillis()
            ))
            .send()
            .join();
    }

    @JobWorker(type = "Periksa_Informasi_Akun", autoComplete = false)
    public void handleAccountInformationCheck(final JobClient client, final ActivatedJob job) {
        LOG.info("Memeriksa informasi akun (job={})", job.getKey());
        Map<String, Object> vars = job.getVariablesAsMap();
        String email = firstNonBlank(stringVal(vars, "email"), stringVal(vars, "accountEmail"), "");
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            client.newThrowErrorCommand(job.getKey())
                .errorCode("ACCOUNT_VALIDATION_FAILED")
                .errorMessage("Informasi akun tidak valid: " + email)
                .send()
                .join();
            return;
        }
        client.newCompleteCommand(job.getKey())
            .variables(Map.of(
                "accountValidationStatus", "VALID",
                "validationErrorMessage", ""
            ))
            .send()
            .join();
    }

    @JobWorker(type = "Redirect_Setelah_Pendaftaran")
    public Map<String, Object> handleRedirectAfterRegistration(final ActivatedJob job) {
        LOG.info("Melakukan redirect setelah pendaftaran (job={})", job.getKey());
        Map<String, Object> vars = job.getVariablesAsMap();
        boolean ok = vars != null && vars.get("email") != null && !vars.get("email").toString().isBlank();
        return Map.of(
            "redirectSuccessful", ok,
            "authAction", ok ? "LOGIN" : "ERROR"
        );
    }

    @JobWorker(type = "Pengecekan akun admin")
    public Map<String, Object> handleCheckAdminAccount(final ActivatedJob job) {
        LOG.info("Memeriksa akun admin pendaftaran (job={})", job.getKey());
        return Map.of("adminAuthenticated", true);
    }

    @JobWorker(type = "Pengecekan_akun_admin_KUI")
    public Map<String, Object> handleCheckKuiAdminAccount(final ActivatedJob job) {
        LOG.info("Memeriksa akun admin KUI & menyiapkan dokumen mahasiswa (job={})", job.getKey());
        Map<String, Object> result = new HashMap<>(collectStudentDocuments(job.getVariablesAsMap()));
        result.put("kuiAdminAuthenticated", true);
        return result;
    }

    @JobWorker(type = "Data_dikirim_ke_database")
    public Map<String, Object> handleSaveToDatabase(final ActivatedJob job) {
        LOG.info("Menyimpan data pendaftaran ke database (job={})", job.getKey());
        Long id = upsertPendaftaran(job.getVariablesAsMap(), "VERIFIKASI_KUI");
        return Map.of("pendaftaranId", id);
    }

    @JobWorker(type = "Data masuk dari database")
    public Map<String, Object> handleSyncDatabase(final ActivatedJob job) {
        LOG.info("Sinkronisasi data pendaftaran dengan database (job={})", job.getKey());
        Map<String, Object> vars = job.getVariablesAsMap();
        String status = vars != null && vars.containsKey("verifikasiData") ? "VERIFIKASI_PENDAFTARAN" : "PROSES";
        Long id = upsertPendaftaran(vars, status);
        Map<String, Object> result = new HashMap<>(collectStudentDocuments(vars));
        result.put("pendaftaranId", id);
        return result;
    }

    @JobWorker(type = "send-payment-rejection-notification")
    public Map<String, Object> handlePaymentRejectionNotification(final ActivatedJob job) {
        LOG.info("Mengirim notifikasi penolakan pembayaran ke mahasiswa (job={})", job.getKey());
        Long id = upsertPendaftaran(job.getVariablesAsMap(), "PEMBAYARAN_DITOLAK");
        return Map.of("pendaftaranId", id, "paymentNotificationSent", true);
    }

    @JobWorker(type = "send-status-notification")
    public Map<String, Object> handleStatusNotification(final ActivatedJob job) {
        LOG.info("Mengirim notifikasi status akhir pendaftaran (job={})", job.getKey());
        Long id = upsertPendaftaran(job.getVariablesAsMap(), "SELESAI");
        return Map.of("pendaftaranId", id, "finalNotificationSent", true);
    }

    private Map<String, Object> collectStudentDocuments(Map<String, Object> vars) {
        java.util.List<Object> allDocs = new java.util.ArrayList<>();
        java.util.List<Map<String, Object>> availableDocs = new java.util.ArrayList<>();
        if (vars != null) {
            Map<String, String> docFields = new java.util.LinkedHashMap<>();
            docFields.put("filepicker_e0gcg", "Paspor");
            docFields.put("filepicker_wlit3e", "Visa");
            docFields.put("filepicker_fhtaa", "KTP Orang Asing");
            docFields.put("filepicker_p4e43w", "Surat Lapor Kelurahan");
            docFields.put("filepicker_91t23", "STM/SKLT Kepolisian");

            for (Map.Entry<String, String> entry : docFields.entrySet()) {
                Object val = vars.get(entry.getKey());
                if (val instanceof java.util.List<?> list) {
                    for (Object item : list) {
                        if (item != null) {
                            allDocs.add(item);
                            String fileName = extractFileName(item, entry.getValue());
                            availableDocs.add(Map.of("label", entry.getValue() + " — " + fileName, "value", fileName));
                        }
                    }
                } else if (val != null) {
                    allDocs.add(val);
                    availableDocs.add(Map.of("label", entry.getValue(), "value", entry.getKey()));
                }
            }
        }
        Map<String, Object> out = new HashMap<>();
        out.put("allStudentDocuments", allDocs);
        out.put("availableDocuments", availableDocs);
        return out;
    }

    private String extractFileName(Object docObj, String fallback) {
        if (docObj instanceof Map<?, ?> map) {
            Object meta = map.get("metadata");
            if (meta instanceof Map<?, ?> metaMap && metaMap.get("fileName") != null) {
                return metaMap.get("fileName").toString();
            }
            if (map.get("documentId") != null) {
                return map.get("documentId").toString();
            }
        }
        return fallback;
    }

    private Long upsertPendaftaran(Map<String, Object> vars, String status) {
        Long id = parseLong(vars != null ? vars.get("pendaftaranId") : null);
        Pendaftaran pendaftaran = (id != null)
            ? pendaftaranRepository.findById(id).orElseGet(Pendaftaran::new)
            : new Pendaftaran();

        String fullName = stringVal(vars, "fullName");
        if (fullName == null) {
            String first = stringVal(vars, "firstName");
            String last = stringVal(vars, "lastName");
            fullName = ((first != null ? first : "") + " " + (last != null ? last : "")).trim();
        }
        pendaftaran.setNama(fullName != null && !fullName.isBlank() ? fullName : "Calon Mahasiswa");
        pendaftaran.setEmail(firstNonBlank(stringVal(vars, "email"), "unknown@example.com"));
        pendaftaran.setNegara(firstNonBlank(stringVal(vars, "nationality"), stringVal(vars, "country"), "UNKNOWN"));
        pendaftaran.setStatus(status);
        if (pendaftaran.getTanggalDaftar() == null) {
            pendaftaran.setTanggalDaftar(LocalDate.now());
        }

        return pendaftaranRepository.save(pendaftaran).getId();
    }

    private Long parseLong(Object val) {
        if (val instanceof Number n) return n.longValue();
        if (val instanceof String s && !s.isBlank()) {
            try { return Long.parseLong(s); } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private String stringVal(Map<String, Object> vars, String key) {
        if (vars == null) return null;
        Object val = vars.get(key);
        return val != null ? val.toString() : null;
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return "UNKNOWN";
    }
}
