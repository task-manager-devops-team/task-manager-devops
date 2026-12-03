package com.example.backend.reminder.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * US16 : job planifié (cron). Par défaut toutes les heures ; REMINDER_CRON permet de le changer
 * et la valeur "-" le désactive (c'est le cas dans les tests).
 */
@Component
public class ReminderJob {

    private final ReminderService reminders;

    public ReminderJob(ReminderService reminders) {
        this.reminders = reminders;
    }

    @Scheduled(cron = "${app.reminders.cron:0 0 * * * *}")
    public void run() {
        reminders.sendDueReminders();
    }
}
