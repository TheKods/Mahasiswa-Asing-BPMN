package io.university.gunadarma;

import io.camunda.client.api.response.ActivatedJob;
import io.university.gunadarma.entity.Pendaftaran;
import io.university.gunadarma.repository.PendaftaranRepository;
import io.university.gunadarma.worker.RegistrationWorker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegistrationWorkerTest {

    @Mock
    private PendaftaranRepository pendaftaranRepository;

    @Mock
    private ActivatedJob job;

    @InjectMocks
    private RegistrationWorker worker;

    @Test
    void createPaymentDocumentGeneratesVirtualAccountAndPendingStatus() {
        when(job.getKey()).thenReturn(1L);
        Map<String, Object> result = worker.handleCreatePaymentDocument(job);

        assertThat(result.get("paymentDocumentNumber").toString()).startsWith("DOC-");
        assertThat(result.get("virtualAccountNumber").toString()).startsWith("8881");
        assertThat(result.get("paymentStatus")).isEqualTo("PENDING");
    }

    @Test
    void saveToDatabasePersistsPendaftaranAndReturnsId() {
        when(job.getKey()).thenReturn(2L);
        when(job.getVariablesAsMap()).thenReturn(Map.of(
            "fullName", "Aisyah Rahman",
            "email", "aisyah@example.com",
            "nationality", "MY"
        ));
        Pendaftaran saved = new Pendaftaran();
        saved.setId(42L);
        when(pendaftaranRepository.save(any(Pendaftaran.class))).thenReturn(saved);

        Map<String, Object> result = worker.handleSaveToDatabase(job);
        assertThat(result.get("pendaftaranId")).isEqualTo(42L);
    }
}
