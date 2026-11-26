
package com.ecoscan;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Controller
public class EcoScanController {

    private final ReportRepository repository;

    public EcoScanController(ReportRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/")
    public String home() {
        return "index";
    }

    @PostMapping("/reports")
    public String submitReport(
            @RequestParam String reporterName,
            @RequestParam String category,
            @RequestParam String severity,
            @RequestParam String location,
            @RequestParam String description) {

        EnvironmentalReport report = new EnvironmentalReport();

        report.setReporterName(reporterName);
        report.setCategory(category);
        report.setSeverity(severity);
        report.setLocation(location);
        report.setDescription(description);
        report.setStatus("Pending");

        repository.save(report);

        return "redirect:/?success";
    }

    @GetMapping("/admin")
    public String admin(Model model) {
        model.addAttribute("reports", repository.findAll());
        return "admin";
    }

    @PostMapping("/admin/assign")
    public String assignTeam(
            @RequestParam Long id,
            @RequestParam String assignedTeam) {

        EnvironmentalReport report =
                repository.findById(id).orElse(null);

        if (report != null &&
                assignedTeam != null &&
                !assignedTeam.isBlank()) {

            report.setAssignedTeam(assignedTeam);
            report.setStatus("In Progress");
            report.setAssignedAt(LocalDateTime.now());

            repository.save(report);
        }

        return "redirect:/admin";
    }

    // Cleaning Team Dashboard
    @GetMapping("/team")
    public String teamDashboard(
            @RequestParam(defaultValue = "Team Alpha") String team,
            Model model) {

        List<EnvironmentalReport> teamReports =
                repository.findAll().stream()
                        .filter(report ->
                                team.equals(report.getAssignedTeam()))
                        .toList();

        model.addAttribute("reports", teamReports);
        model.addAttribute("teamName", team);

        return "team";
    }

    // Upload Before and After Cleaning Photos
    @PostMapping("/team/upload")
    public String uploadPhotos(
            @RequestParam Long id,
            @RequestParam String team,
            @RequestParam("beforePhoto") MultipartFile beforePhoto,
            @RequestParam("afterPhoto") MultipartFile afterPhoto,
            @RequestParam(required = false) String teamRemarks)
            throws IOException {

        EnvironmentalReport report =
                repository.findById(id).orElse(null);

        if (report == null ||
                !team.equals(report.getAssignedTeam())) {
            return "redirect:/team?team=" + team;
        }

        if (beforePhoto.isEmpty() || afterPhoto.isEmpty() ||
                !isAllowedImage(beforePhoto) ||
                !isAllowedImage(afterPhoto)) {
            return "redirect:/team?team=" + team + "&error=invalid";
        }

        String beforePath = saveImage(beforePhoto);
        String afterPath = saveImage(afterPhoto);

        report.setBeforeImagePath(beforePath);
        report.setAfterImagePath(afterPath);
        report.setTeamRemarks(teamRemarks);
        report.setStatus("Awaiting Verification");

        repository.save(report);

        return "redirect:/team?team=" + team + "&uploaded";
    }

    private boolean isAllowedImage(MultipartFile file) {
        String type = file.getContentType();

        return type != null &&
                (type.equals("image/jpeg") ||
                 type.equals("image/png") ||
                 type.equals("image/webp"));
    }

    private String saveImage(MultipartFile file)
            throws IOException {

        String extension;

        switch (file.getContentType()) {
            case "image/jpeg" -> extension = ".jpg";
            case "image/png" -> extension = ".png";
            case "image/webp" -> extension = ".webp";
            default -> throw new IOException("Unsupported image type");
        }

        Path uploadDirectory =
                Paths.get("uploads").toAbsolutePath().normalize();

        Files.createDirectories(uploadDirectory);

        String fileName = UUID.randomUUID() + extension;

        Path destination =
                uploadDirectory.resolve(fileName).normalize();

        Files.copy(file.getInputStream(), destination,
                StandardCopyOption.REPLACE_EXISTING);

        return "/uploads/" + fileName;
    }

    // Admin Status Update
    @PostMapping("/admin/update-status")
    public String updateStatus(
            @RequestParam Long id,
            @RequestParam String status) {

        EnvironmentalReport report =
                repository.findById(id).orElse(null);

        if (report != null &&
                (status.equals("Pending") ||
                 status.equals("In Progress") ||
                 status.equals("Awaiting Verification") ||
                 status.equals("Resolved"))) {

            report.setStatus(status);

            if (status.equals("Resolved")) {
                report.setCompletedAt(LocalDateTime.now());
            }

            repository.save(report);
        }

        return "redirect:/admin";
    }
}
