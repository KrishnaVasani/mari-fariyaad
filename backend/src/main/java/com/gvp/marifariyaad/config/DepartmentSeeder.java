package com.gvp.marifariyaad.config;

import com.gvp.marifariyaad.entity.Department;
import com.gvp.marifariyaad.entity.Role;
import com.gvp.marifariyaad.entity.User;
import com.gvp.marifariyaad.repository.DepartmentRepository;
import com.gvp.marifariyaad.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Idempotently seeds the 18 official departments and ensures every Department
 * Head-level department has exactly one assigned ADMIN account.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DepartmentSeeder implements CommandLineRunner {

    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.admin-password:}")
    private String configuredSeedPassword;

    private record Seed(String code, String en, String gu, String hi) {}

    private static final List<Seed> OFFICIAL_DEPARTMENTS = List.of(
            new Seed("GUJARATI", "Gujarati Department", "ગુજરાતી વિભાગ", "गुजराती विभाग"),
            new Seed("HINDI", "Hindi Department", "હિન્દી વિભાગ", "हिंदी विभाग"),
            new Seed("ENGLISH", "English Department", "અંગ્રેજી વિભાગ", "अंग्रेज़ी विभाग"),
            new Seed("ECONOMICS", "Economics Department", "અર્થશાસ્ત્ર વિભાગ", "अर्थशास्त्र विभाग"),
            new Seed("HISTORY_CULTURE", "History and Culture Department", "ઇતિહાસ અને સંસ્કૃતિ વિભાગ", "इतिहास और संस्कृति विभाग"),
            new Seed("SOCIOLOGY", "Sociology Department", "સમાજશાસ્ત્ર વિભાગ", "समाजशास्त्र विभाग"),
            new Seed("GANDHIAN_STUDIES", "Gandhian Studies Department", "ગાંધી વિચાર વિભાગ", "गांधी विचार विभाग"),
            new Seed("EDUCATION", "Education Department", "શિક્ષણ વિભાગ", "शिक्षा विभाग"),
            new Seed("SOCIAL_WORK_RURAL_DEV", "Social Work and Rural Development Department", "સમાજકાર્ય અને ગ્રામ વિકાસ વિભાગ", "समाजकार्य और ग्राम विकास विभाग"),
            new Seed("JOURNALISM_MASS_COMM", "Journalism and Mass Communication Department", "પત્રકારત્વ અને જનસંચાર વિભાગ", "पत्रकारिता और जनसंचार विभाग"),
            new Seed("LIBRARY_INFO_SCIENCE", "Library and Information Science Department", "ગ્રંથાલય અને માહિતી વિજ્ઞાન વિભાગ", "पुस्तकालय और सूचना विज्ञान विभाग"),
            new Seed("PHYSICAL_EDUCATION", "Physical Education Department", "શારીરિક શિક્ષણ વિભાગ", "शारीरिक शिक्षा विभाग"),
            new Seed("YOGA", "Yoga Department", "યોગ વિભાગ", "योग विभाग"),
            new Seed("MICROBIOLOGY", "Microbiology Department", "સૂક્ષ્મજીવવિજ્ઞાન વિભાગ", "सूक्ष्मजीव विज्ञान विभाग"),
            new Seed("FOOD_NUTRITION", "Food and Nutrition Department", "આહાર અને પોષણ વિભાગ", "आहार और पोषण विभाग"),
            new Seed("MANAGEMENT", "Management Department", "વ્યવસ્થાપન વિભાગ", "प्रबंधन विभाग"),
            new Seed("COMPUTER_SCIENCE", "Computer Science Department", "કોમ્પ્યુટર સાયન્સ વિભાગ", "कंप्यूटर विज्ञान विभाग"),
            new Seed("COMMERCE", "Commerce Department", "વાણિજ્ય વિભાગ", "वाणिज्य विभाग")
    );

    @Override
    @Transactional
    public void run(String... args) {
        String initialPassword = (configuredSeedPassword != null && !configuredSeedPassword.isBlank())
                ? configuredSeedPassword.trim()
                : UUID.randomUUID().toString();
        boolean usingRandomPassword = configuredSeedPassword == null || configuredSeedPassword.isBlank();

        // Ensure primary Estate Admin exists
        userRepository.findByEmailIgnoreCase("admin@gujaratvidyapith.org")
                .orElseGet(() -> userRepository.save(User.builder()
                        .fullName("Estate Administrator")
                        .email("admin@gujaratvidyapith.org")
                        .mobile("9999999999")
                        .gender("Other")
                        .passwordHash(passwordEncoder.encode(initialPassword))
                        .role(Role.ADMIN)
                        .campusRole("Authorized Person")
                        .department("Estate Administration")
                        .enabled(true)
                        .build()));

        int order = 1;
        int inserted = 0;
        int assignedAdmins = 0;

        for (Seed seed : OFFICIAL_DEPARTMENTS) {
            Department dept = departmentRepository.findByCode(seed.code()).orElse(null);
            if (dept == null) {
                User deptAdmin = ensureDepartmentAdmin(seed, initialPassword);
                departmentRepository.save(Department.builder()
                        .code(seed.code())
                        .nameEn(seed.en())
                        .nameGu(seed.gu())
                        .nameHi(seed.hi())
                        .displayOrder(order)
                        .active(true)
                        .adminUser(deptAdmin)
                        .build());
                inserted++;
            } else if (dept.getAdminUser() == null) {
                User deptAdmin = ensureDepartmentAdmin(seed, initialPassword);
                dept.setAdminUser(deptAdmin);
                departmentRepository.save(dept);
                assignedAdmins++;
            }
            order++;
        }

        if (inserted > 0 || assignedAdmins > 0) {
            log.info("Department master list: seeded {} new department(s), assigned {} missing admin(s) (official count: {}).",
                    inserted, assignedAdmins, OFFICIAL_DEPARTMENTS.size());
            if (usingRandomPassword) {
                log.info("SEED_ADMIN_PASSWORD was not set; seeded admin accounts were created with random passwords. "
                        + "Set SEED_ADMIN_PASSWORD in .env or reset via SQL / Forgot Password before admin login.");
            }
        }
    }

    private User ensureDepartmentAdmin(Seed seed, String initialPassword) {
        String email = "hod." + seed.code().toLowerCase() + "@gujaratvidyapith.org";
        return userRepository.findByEmailIgnoreCase(email)
                .map(existing -> {
                    if (existing.getRole() != Role.ADMIN) {
                        existing.setRole(Role.ADMIN);
                        return userRepository.save(existing);
                    }
                    return existing;
                })
                .orElseGet(() -> userRepository.save(User.builder()
                        .fullName("Head - " + seed.en())
                        .email(email)
                        .mobile("9999999999")
                        .gender("Other")
                        .passwordHash(passwordEncoder.encode(initialPassword))
                        .role(Role.ADMIN)
                        .campusRole("Faculty")
                        .department(seed.en())
                        .enabled(true)
                        .build()));
    }
}
