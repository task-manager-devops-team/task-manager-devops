package com.example.backend.history.web;

import com.example.backend.history.dto.HistoryResponse;
import com.example.backend.history.service.HistoryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/history")
public class HistoryController {

    private final HistoryService service;

    public HistoryController(HistoryService service) {
        this.service = service;
    }

    @GetMapping
    public List<HistoryResponse> list(@RequestParam(required = false) Long taskId) {
        return service.list(taskId);
    }
}
