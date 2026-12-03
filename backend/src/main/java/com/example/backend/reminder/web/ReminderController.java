package com.example.backend.reminder.web;

import com.example.backend.reminder.dto.ReminderResponse;
import com.example.backend.reminder.service.ReminderService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** US16 : rappels de l'utilisateur connecté, affichés dans la cloche de l'entête. */
@RestController
@RequestMapping("/api/reminders")
public class ReminderController {

    private final ReminderService service;

    public ReminderController(ReminderService service) {
        this.service = service;
    }

    @GetMapping
    public List<ReminderResponse> mine() {
        return service.mine();
    }
}
