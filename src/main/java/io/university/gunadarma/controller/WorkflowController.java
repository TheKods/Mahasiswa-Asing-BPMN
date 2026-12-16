package io.university.gunadarma.controller;

import io.camunda.client.CamundaClient;
import io.university.gunadarma.PendaftaranMahasiswaAsingApplication;
import io.university.gunadarma.entity.Pendaftaran;
import io.university.gunadarma.repository.PendaftaranRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class WorkflowController {

    private final CamundaClient camundaClient;
    private final PendaftaranRepository pendaftaranRepository;

    @Value("${CAMUNDA_PUBLIC_URL:${camunda.client.rest-address:http://127.0.0.1:8088}}")
    private String camundaWebUrl;

    public WorkflowController(CamundaClient camundaClient, PendaftaranRepository pendaftaranRepository) {
        this.camundaClient = camundaClient;
        this.pendaftaranRepository = pendaftaranRepository;
    }

    @GetMapping({"/workflow", "/pendaftaran", "/status"})
    public String workflowHome(Model model) {
        List<Pendaftaran> all = pendaftaranRepository.findAll();
        long total = all.size();
        long selesai = all.stream().filter(p -> "SELESAI".equalsIgnoreCase(p.getStatus())).count();
        long ditolak = all.stream().filter(p -> "PEMBAYARAN_DITOLAK".equalsIgnoreCase(p.getStatus())).count();
        long aktif = total - selesai;

        model.addAttribute("pendaftaranList", pendaftaranRepository.findTop10ByOrderByTanggalDaftarDesc());
        model.addAttribute("totalCount", total);
        model.addAttribute("activeCount", aktif);
        model.addAttribute("rejectedCount", ditolak);
        model.addAttribute("completedCount", selesai);
        model.addAttribute("tasklistUrl", camundaWebUrl + "/tasklist");
        model.addAttribute("operateUrl", camundaWebUrl + "/operate");
        return "workflow";
    }

    @GetMapping("/workflow/start")
    public String startProcessGetFallback() {
        return "redirect:/workflow";
    }

    @PostMapping("/workflow/start")
    public String startProcess(
            @RequestParam(required = false) String fullName,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String nationality,
            RedirectAttributes redirectAttributes) {
        try {
            Pendaftaran p = new Pendaftaran();
            p.setNama(fullName != null && !fullName.isBlank() ? fullName.trim() : "Calon Mahasiswa");
            p.setEmail(email != null && !email.isBlank() ? email.trim() : "pending@gunadarma.ac.id");
            p.setNegara(nationality != null && !nationality.isBlank() ? nationality.trim().toUpperCase() : "INTL");
            p.setStatus("MULAI_PROSES");
            p.setTanggalDaftar(LocalDate.now());
            Pendaftaran saved = pendaftaranRepository.save(p);

            Map<String, Object> vars = new HashMap<>();
            vars.put("registrationType", "INTERNATIONAL_STUDENT");
            vars.put("initialStatus", "STARTED");
            vars.put("pendaftaranId", saved.getId());
            if (fullName != null && !fullName.isBlank()) vars.put("fullName", fullName.trim());
            if (email != null && !email.isBlank()) vars.put("email", email.trim());
            if (nationality != null && !nationality.isBlank()) vars.put("nationality", nationality.trim().toUpperCase());

            var event = camundaClient.newCreateInstanceCommand()
                    .bpmnProcessId(PendaftaranMahasiswaAsingApplication.PROCESS_ID)
                    .latestVersion()
                    .variables(vars)
                    .send()
                    .join();
            redirectAttributes.addFlashAttribute(
                    "message",
                    "Proses Camunda 8.10 berhasil dimulai (Key: " + event.getProcessInstanceKey() + "). Silakan lanjutkan pengisian form di Camunda Tasklist."
            );
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Gagal memulai proses di Camunda 8.10: " + e.getMessage()
            );
        }
        return "redirect:/workflow";
    }

    @GetMapping(value = "/api/workflow/bpmn", produces = MediaType.APPLICATION_XML_VALUE)
    @ResponseBody
    public ResponseEntity<String> getBpmnXml() throws IOException {
        ClassPathResource resource = new ClassPathResource("bpmn/pendaftaran-mahasiswa-asing-gunadarma.bpmn");
        String xml = resource.getContentAsString(StandardCharsets.UTF_8);
        return ResponseEntity.ok(xml);
    }

    @GetMapping("/api/workflow/status")
    @ResponseBody
    public Map<String, Object> getCamundaStatus() {
        Map<String, Object> status = new HashMap<>();
        try {
            var topology = camundaClient.newTopologyRequest().send().join();
            status.put("online", true);
            status.put("clusterSize", topology.getClusterSize());
            status.put("partitionsCount", topology.getPartitionsCount());
            status.put("gatewayVersion", topology.getGatewayVersion());
        } catch (Exception e) {
            status.put("online", false);
            status.put("error", e.getMessage());
        }
        return status;
    }
}
