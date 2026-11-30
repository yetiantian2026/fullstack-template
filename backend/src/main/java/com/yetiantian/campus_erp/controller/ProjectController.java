package com.yetiantian.campus_erp.controller;

import com.yetiantian.campus_erp.domain.Project;
import com.yetiantian.campus_erp.dto.ProjectSummary;
import com.yetiantian.campus_erp.repository.ProjectRepository;
import com.yetiantian.campus_erp.service.ApplicationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ApplicationService service;
    private final ProjectRepository projectRepository;


    public ProjectController(ApplicationService service, ProjectRepository projectRepository) {
        this.service = service;
        this.projectRepository = projectRepository;
    }

    @GetMapping("/{id}/summary")
    public ProjectSummary summary(@PathVariable Long id) {
        return service.summary(id);
    }
    @GetMapping
    public List<Project> list(@RequestParam Long memberId) {
        return projectRepository.findByMemberId(memberId);
    }
}