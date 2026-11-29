package dev.postula.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** El reloj se inyecta para que las reglas con fechas (recordatorios, estadísticas) sean testeables. */
@Configuration
public class ClockConfig {

    @Bean
    Clock clock(@Value("${postula.timezone:Europe/Madrid}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
