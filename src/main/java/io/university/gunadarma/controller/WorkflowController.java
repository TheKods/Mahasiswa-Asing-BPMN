package io.university.gunadarma.controller;

import io.camunda.client.CamundaClient;
import io.university.gunadarma.PendaftaranMahasiswaAsingApplication;
import io.university.gunadarma.repository.PendaftaranRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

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
        model.addAttribute("pendaftaranList", pendaftaranRepository.findTop10ByOrderByTanggalDaftarDesc());
        model.addAttribute("tasklistUrl", camundaWebUrl + "/tasklist");
        model.addAttribute("operateUrl", camundaWebUrl + "/operate");
        return "workflow";
    }

    @PostMapping("/workflow/start")
    public String startProcess(RedirectAttributes redirectAttributes) {
        try {
            var event = camundaClient.newCreateInstanceCommand()
                    .bpmnProcessId(PendaftaranMahasiswaAsingApplication.PROCESS_ID)
                    .latestVersion()
                    .variables(Map.of(
                            "registrationType", "INTERNATIONAL_STUDENT",
                            "initialStatus", "STARTED"
                    ))
                    .send()
                    .join();
            redirectAttributes.addFlashAttribute(
                    "message",
                    "Proses Camunda 8.10 berhasil dimulai (Process Instance Key: " + event.getProcessInstanceKey() + "). Buka Tasklist untuk mengisi form."
            );
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Gagal terhubung ke Camunda 8.10 (" + e.getMessage() + "). Pastikan c8run.exe start sudah berjalan."
            );
        }
        return "redirect:/workflow";
    }
}
