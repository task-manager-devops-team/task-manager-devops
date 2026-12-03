package com.example.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Active les tâches planifiées (@Scheduled), utilisées par le rappel d'échéance (US16). */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
