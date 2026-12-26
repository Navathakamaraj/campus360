package com.campus360.config;

import com.campus360.entity.CompanyAlias;
import com.campus360.entity.EventCheckpoint;
import com.campus360.entity.Person;
import com.campus360.entity.Role;
import com.campus360.entity.User;
import com.campus360.repository.CompanyAliasRepository;
import com.campus360.repository.EventCheckpointRepository;
import com.campus360.repository.PersonRepository;
import com.campus360.repository.RoleRepository;
import com.campus360.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;

/**
 * Idempotently ensures core reference rows (roles, event checkpoints, aliases) exist.
 * Creates an initial admin account ONLY when BOOTSTRAP_ADMIN_PASSWORD is explicitly provided via env.
 */
@Component
public class BootstrapDataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapDataInitializer.class);

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PersonRepository personRepository;
    private final EventCheckpointRepository checkpointRepository;
    private final CompanyAliasRepository aliasRepository;
    private final PasswordEncoder passwordEncoder;

    private final boolean seedEnabled;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminName;

    public BootstrapDataInitializer(
        RoleRepository roleRepository,
        UserRepository userRepository,
        PersonRepository personRepository,
        EventCheckpointRepository checkpointRepository,
        CompanyAliasRepository aliasRepository,
        PasswordEncoder passwordEncoder,
        @Value("${app.bootstrap.seed-enabled:true}") boolean seedEnabled,
        @Value("${app.bootstrap.admin-email:admin@maatram.org}") String adminEmail,
        @Value("${app.bootstrap.admin-password:}") String adminPassword,
        @Value("${app.bootstrap.admin-name:Admin 1}") String adminName
    ) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.personRepository = personRepository;
        this.checkpointRepository = checkpointRepository;
        this.aliasRepository = aliasRepository;
        this.passwordEncoder = passwordEncoder;
        this.seedEnabled = seedEnabled;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.adminName = adminName;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!seedEnabled) return;

        ensureRole("ROLE_ADMIN", "Full Campus360 administrator access");
        ensureRole("ROLE_STAFF", "Staff reviewer with admissions and student management access");
        ensureRole("ROLE_APPLICANT", "Verified applicant portal access");
        ensureRole("ROLE_STUDENT", "Active enrolled student dashboard access");
        ensureRole("ROLE_ALUMNI", "Graduated alumnus dashboard access");

        ensureCheckpoint("email_notifier");
        ensureCheckpoint("report_builder");

        Map.of(
            "tcs", "tata consultancy services",
            "zoho corp", "zoho corporation",
            "l&t", "larsen and toubro"
        ).forEach((alias, normalized) -> {
            if (aliasRepository.findByAliasIgnoreCase(alias).isEmpty()) {
                CompanyAlias ca = new CompanyAlias();
                ca.setAlias(alias);
                ca.setNormalizedName(normalized);
                aliasRepository.save(ca);
            }
        });

        if (adminPassword != null && !adminPassword.isBlank() && !userRepository.existsByEmailIgnoreCase(adminEmail)) {
            Role adminRole = roleRepository.findByName("ROLE_ADMIN").orElseThrow();
            Person p = personRepository.findByEmailIgnoreCase(adminEmail).orElseGet(() -> {
                Person created = new Person();
                created.setFirstName(adminName);
                created.setLastName("Admin");
                created.setEmail(adminEmail.trim().toLowerCase());
                return personRepository.save(created);
            });
            User user = new User();
            user.setPerson(p);
            user.setEmail(adminEmail.trim().toLowerCase());
            user.setName(adminName);
            user.setPasswordHash(passwordEncoder.encode(adminPassword));
            user.setUserType("ADMIN");
            user.setIsActive(true);
            user.setRoles(Set.of(adminRole));
            userRepository.save(user);
            log.info("Bootstrapped initial admin user: {}", user.getEmail());
        } else if (!userRepository.existsByEmailIgnoreCase(adminEmail)) {
            log.info("No admin user seeded because BOOTSTRAP_ADMIN_PASSWORD is empty.");
        }
    }

    private void ensureRole(String name, String description) {
        if (roleRepository.findByName(name).isEmpty()) {
            roleRepository.save(new Role(name, description));
        }
    }

    private void ensureCheckpoint(String consumer) {
        if (checkpointRepository.findByConsumerName(consumer).isEmpty()) {
            EventCheckpoint cp = new EventCheckpoint();
            cp.setConsumerName(consumer);
            cp.setLastProcessedEventId(0L);
            checkpointRepository.save(cp);
        }
    }
}
