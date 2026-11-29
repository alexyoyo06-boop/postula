package dev.postula.config;

import static dev.postula.applications.ApplicationStatus.*;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.postula.applications.ApplicationStatus;
import dev.postula.applications.JobApplication;
import dev.postula.applications.JobApplicationRepository;
import dev.postula.applications.Modality;
import dev.postula.auth.User;
import dev.postula.auth.UserRepository;

/**
 * Con el perfil "demo" crea la cuenta demo@postula.dev / postula-demo con candidaturas de ejemplo,
 * para que quien abra la demo pública vea la app con datos.
 */
@Component
@Profile("demo")
public class DemoData implements ApplicationRunner {

    public static final String EMAIL = "demo@postula.dev";
    public static final String PASSWORD = "postula-demo";
    private static final Logger log = LoggerFactory.getLogger(DemoData.class);

    private final UserRepository users;
    private final JobApplicationRepository apps;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public DemoData(UserRepository users, JobApplicationRepository apps, PasswordEncoder encoder, Clock clock) {
        this.users = users;
        this.apps = apps;
        this.encoder = encoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByEmail(EMAIL)) {
            return;
        }
        User demo = users.save(new User(EMAIL, "Demo", encoder.encode(PASSWORD)));
        LocalDate today = LocalDate.now(clock);

        add(demo, today, "Holaluz", "Frontend Developer React", "LinkedIn", "Barcelona", Modality.HYBRID,
                30000, 36000, 24, INTERVIEW, 6, TECHNICAL_TEST, 11);
        add(demo, today, "EDISA", "Programador Junior Java", "InfoJobs", "Sant Cugat del Vallès",
                Modality.ONSITE, 24000, 27000, 2);
        add(demo, today, "Factorial", "Junior Full Stack (Next.js)", "Web de la empresa", "Barcelona",
                Modality.HYBRID, 28000, 32000, 31, INTERVIEW, 5, INTERVIEW, 12, OFFER, 20);
        add(demo, today, "Sosmatic", "Técnico Helpdesk N1", "InfoJobs", "Barcelona", Modality.ONSITE,
                null, null, 9, REJECTED, 4);
        add(demo, today, "Wallapop", "Frontend Engineer", "LinkedIn", "Barcelona", Modality.REMOTE,
                38000, 45000, 15, REJECTED, 9);
        add(demo, today, "Seat:Code", "Desarrollador/a Web Junior", "Tecnoempleo", "Martorell",
                Modality.HYBRID, 27000, 30000, 12);
        add(demo, today, "Typeform", "Frontend Developer", "LinkedIn", "Barcelona", Modality.HYBRID,
                null, null, 8);
        add(demo, today, "Glovo", "Software Engineer Intern", "Indeed", "Barcelona", Modality.HYBRID,
                null, null, 40, INTERVIEW, 7, REJECTED, 14);
        add(demo, today, "Mercadona Tech", "Frontend Developer", "Web de la empresa", "Valencia",
                Modality.REMOTE, 32000, 40000, -1);
        add(demo, today, "Cabify", "Junior Backend (Java)", "Indeed", "Madrid", Modality.REMOTE,
                null, null, 19, WITHDRAWN, 3);
        add(demo, today, "Bitpanda", "Frontend Engineer (React)", "LinkedIn", "Barcelona", Modality.HYBRID,
                null, null, 4);
        add(demo, today, "Ulabox", "Desarrollador Shopify", "Tecnoempleo", "Barcelona", Modality.HYBRID,
                25000, 28000, 27, INTERVIEW, 10, TECHNICAL_TEST, 13, REJECTED, 18);
        log.info("Cuenta demo creada: {} / {}", EMAIL, PASSWORD);
    }

    /**
     * @param daysAgo días desde que se envió (-1 = guardada sin enviar)
     * @param steps   pares (estado, días después del envío)
     */
    private void add(User user, LocalDate today, String company, String position, String source, String location,
            Modality modality, Integer salaryMin, Integer salaryMax, int daysAgo, Object... steps) {
        ZoneId zone = clock.getZone();
        LocalDate appliedOn = daysAgo < 0 ? null : today.minusDays(daysAgo);
        LocalDate created = appliedOn != null ? appliedOn.minusDays(1) : today.minusDays(2);
        JobApplication a = new JobApplication(user.getId(), company, position, SAVED,
                created.atTime(10, 0).atZone(zone).toInstant());
        a.updateDetails(company, position, null, location, source, modality, salaryMin, salaryMax, null, null, null,
                created.atTime(10, 0).atZone(zone).toInstant());
        if (appliedOn != null) {
            a.changeStatus(APPLIED, null, appliedOn.atTime(11, 0).atZone(zone).toInstant(), appliedOn, 7);
            for (int i = 0; i < steps.length; i += 2) {
                LocalDate day = appliedOn.plusDays((Integer) steps[i + 1]);
                a.changeStatus((ApplicationStatus) steps[i], null, day.atTime(17, 0).atZone(zone).toInstant(), day, 7);
            }
        }
        apps.save(a);
    }
}
