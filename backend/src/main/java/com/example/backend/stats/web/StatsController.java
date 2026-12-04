package com.example.backend.stats.web;

import com.example.backend.stats.dto.StatsResponse;
import com.example.backend.stats.service.StatsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final StatsService service;

    public StatsController(StatsService service) {
        this.service = service;
    }

    /** days = période de la courbe (7 à 90 jours, 14 par défaut). */
    @GetMapping
    public StatsResponse get(@RequestParam(name = "days", defaultValue = "14") int days) {
        return service.compute(days);
    }
}