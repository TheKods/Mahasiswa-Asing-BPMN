package io.university.gunadarma;

import io.camunda.client.CamundaClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.Map;

@SpringBootApplication
public class PendaftaranMahasiswaAsingApplication implements CommandLineRunner {

    private static final Logger LOG = LoggerFactory.getLogger(PendaftaranMahasiswaAsingApplication.class);
    public static final String PROCESS_ID = "Pendaftaran_Mahasiswa_Asing";

    private final CamundaClient camundaClient;

    @Value("${app.autostart.enabled:false}")
    private boolean autostartEnabled;

    public PendaftaranMahasiswaAsingApplication(CamundaClient camundaClient) {
        this.camundaClient = camundaClient;
    }

    public static void main(String[] args) {
        SpringApplication.run(PendaftaranMahasiswaAsingApplication.class, args);
    }

    @Override
    public void run(final String... args) {
        if (!autostartEnabled) {
            LOG.info("Autostart proses dinonaktifkan. Mulai proses via http://localhost:8080/workflow");
            return;
        }
        var event = camundaClient.newCreateInstanceCommand()
                .bpmnProcessId(PROCESS_ID)
                .latestVersion()
                .variables(Map.of(
                    "registrationType", "INTERNATIONAL_STUDENT",
                    "initialStatus", "STARTED"
                ))
                .send()
                .join();

        LOG.info("Memulai instance proses Camunda 8.10 pendaftaran mahasiswa asing: {}", event.getProcessInstanceKey());
    }
}
