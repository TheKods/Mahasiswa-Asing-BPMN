package io.university.gunadarma.controller.api;

import io.university.gunadarma.entity.Pendaftaran;
import io.university.gunadarma.repository.PendaftaranRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardApiController {

	private final PendaftaranRepository pendaftaranRepository;

	public DashboardApiController(PendaftaranRepository pendaftaranRepository) {
		this.pendaftaranRepository = pendaftaranRepository;
	}

	@GetMapping("/stats")
	public Map<String, Object> getStats() {
		List<Pendaftaran> all = pendaftaranRepository.findAll();
		long total = all.size();
		long completed = all.stream().filter(p -> "SELESAI".equalsIgnoreCase(p.getStatus())).count();
		long rejected = all.stream().filter(p -> "PEMBAYARAN_DITOLAK".equalsIgnoreCase(p.getStatus())).count();
		long active = total - completed;
		double completionRate = total > 0 ? Math.round((completed * 1000.0) / total) / 10.0 : 0.0;

		Map<String, Object> result = new HashMap<>();
		result.put("total", total);
		result.put("completed", completed);
		result.put("active", active);
		result.put("rejected", rejected);
		result.put("completionRate", completionRate);

		Map<String, Long> byStatus = all.stream()
			.collect(Collectors.groupingBy(p -> p.getStatus() != null ? p.getStatus() : "UNKNOWN", Collectors.counting()));
		result.put("byStatus", byStatus);

		DateTimeFormatter ym = DateTimeFormatter.ofPattern("yyyy-MM");
		Map<String, Long> perMonth = all.stream()
			.filter(p -> p.getTanggalDaftar() != null)
			.collect(Collectors.groupingBy(p -> ym.format(p.getTanggalDaftar()), Collectors.counting()));
		result.put("perMonth", perMonth);

		Map<String, Long> countries = all.stream()
			.filter(p -> p.getNegara() != null && !p.getNegara().isBlank())
			.collect(Collectors.groupingBy(p -> p.getNegara().toUpperCase(Locale.ROOT), Collectors.counting()));
		result.put("countries", countries);
		result.put("uniqueCountries", countries.size());

		List<Map<String, Object>> recent = pendaftaranRepository.findTop10ByOrderByTanggalDaftarDesc().stream()
			.limit(6)
			.map(p -> {
				Map<String, Object> item = new HashMap<>();
				item.put("nama", p.getNama());
				item.put("email", p.getEmail());
				item.put("negara", p.getNegara());
				item.put("status", p.getStatus());
				item.put("tanggalDaftar", p.getTanggalDaftar() != null ? p.getTanggalDaftar().toString() : "-");
				return item;
			})
			.toList();
		result.put("recent", recent);

		return result;
	}
}
