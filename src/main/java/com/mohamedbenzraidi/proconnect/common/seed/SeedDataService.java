package com.mohamedbenzraidi.proconnect.common.seed;


import com.mohamedbenzraidi.proconnect.connection.Connection;
import com.mohamedbenzraidi.proconnect.connection.ConnectionRepository;
import com.mohamedbenzraidi.proconnect.connection.ConnectionStatus;
import com.mohamedbenzraidi.proconnect.messaging.Conversation;
import com.mohamedbenzraidi.proconnect.messaging.ConversationRepository;
import com.mohamedbenzraidi.proconnect.messaging.Message;
import com.mohamedbenzraidi.proconnect.messaging.MessageRepository;
import com.mohamedbenzraidi.proconnect.opportunity.*;
import com.mohamedbenzraidi.proconnect.profile.Profile;
import com.mohamedbenzraidi.proconnect.profile.ProfileRepository;
import com.mohamedbenzraidi.proconnect.profile.dto.EducationDto;
import com.mohamedbenzraidi.proconnect.profile.dto.ExperienceDto;
import com.mohamedbenzraidi.proconnect.profile.dto.SkillDto;
import com.mohamedbenzraidi.proconnect.user.Role;
import com.mohamedbenzraidi.proconnect.user.User;
import com.mohamedbenzraidi.proconnect.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
@org.springframework.context.annotation.Profile("dev & !prod")
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
@RequiredArgsConstructor
public class SeedDataService {
    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final OpportunityRepository opportunityRepository;
    private final ConnectionRepository connectionRepository;
    private final ApplicationRepository applicationRepository;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.password:ProConnectDemo123!}")
    private String demoPassword;

    @Transactional
    public void seed() {
        // 1. Accounts and profiles. All names and organizations are fictional.
        User adam = student("adam", "Adam", "Bennani", "Casablanca",
                "Java Backend Engineering Student", "Computer Engineering",
                "Java", "Spring Boot", "PostgreSQL", "Docker", "Git");
        User sara = student("sara", "Sara", "Amrani", "Rabat",
                "Frontend Engineering Student", "Software Engineering",
                "React", "TypeScript", "CSS", "Figma", "Git");
        User salma = student("salma", "Salma", "Idrissi", "Tangier",
                "AI and Data Science Student", "Data Science",
                "Python", "Machine Learning", "Pandas", "SQL", "scikit-learn");
        User mehdi = student("mehdi", "Mehdi", "Tazi", "Casablanca",
                "Cloud and DevOps Student", "Computer Engineering",
                "Linux", "Docker", "Kubernetes", "Jenkins", "Terraform");
        User lina = student("lina", "Lina", "Alaoui", "Rabat",
                "Android Development Student", "Software Engineering",
                "Java", "Android", "Room", "REST APIs", "Git");
        User omar = student("omar", "Omar", "Fassi", "Fez",
                "Full Stack Engineering Student", "Computer Science",
                "Java", "Spring Boot", "React", "SQL", "TypeScript");
        User nour = student("nour", "Nour", "Berrada", "Marrakech",
                "Cybersecurity Student", "Information Security",
                "Linux", "Python", "Networking", "OWASP", "Git");
        User hamza = user("hamza", "Hamza", "Mansouri", Role.STUDENT);
        ensureProfile(hamza, "Engineering Student", null, "Al Hoceima",
                List.of("Java"), List.of(), List.of());

        User youssef = recruiter("youssef", "Youssef", "Alami", "Casablanca", "Atlas Digital Lab");
        User imane = recruiter("imane", "Imane", "Saidi", "Rabat", "Cedar Software Studio");
        User nadia = recruiter("nadia", "Nadia", "Karimi", "Tangier", "Northshore Data Lab");

        // 2. Opportunities, owned by the corresponding recruiter.
        Opportunity backend = opportunity(youssef, "Java Backend Internship", "Atlas Digital Lab",
                "Develop REST APIs, implement business logic, and write integration tests for a Spring Boot application.",
                "Casablanca", "STAGE", "Java, Spring Boot, PostgreSQL, Git");
        Opportunity cloud = opportunity(youssef, "Cloud and DevOps Internship", "Atlas Digital Lab",
                "Build CI/CD pipelines and deploy containerized services to a Kubernetes development environment.",
                "Casablanca", "STAGE", "Docker, Linux, Kubernetes, Jenkins");
        Opportunity fullstack = opportunity(youssef, "Junior Full Stack Developer", "Atlas Digital Lab",
                "Implement responsive frontend features and maintain secure REST APIs.",
                "Casablanca", "CDI", "React, TypeScript, Java, Spring Boot");
        Opportunity frontend = opportunity(imane, "React Frontend Internship", "Cedar Software Studio",
                "Create accessible UI components and integrate REST endpoints in a modern React application.",
                "Rabat", "STAGE", "React, TypeScript, CSS, Git");
        Opportunity mobile = opportunity(imane, "Android Developer Internship", "Cedar Software Studio",
                "Build Android screens, integrate authenticated REST APIs, and implement local storage.",
                "Rabat", "STAGE", "Java, Android, Room, REST APIs");
        Opportunity ui = opportunity(imane, "UI Development Project", "Cedar Software Studio",
                "Implement a responsive interface from design specifications and reusable components.",
                "Remote", "FREELANCE", "React, CSS, TypeScript, Figma");
        Opportunity ai = opportunity(nadia, "Machine Learning Internship", "Northshore Data Lab",
                "Prepare datasets, train classification models, and evaluate their performance.",
                "Tangier", "STAGE", "Python, Pandas, Machine Learning, scikit-learn");
        Opportunity data = opportunity(nadia, "Junior Data Engineer", "Northshore Data Lab",
                "Build data ingestion pipelines and maintain reliable SQL transformations.",
                "Tangier", "CDI", "Python, SQL, PostgreSQL, Docker");
        Opportunity security = opportunity(nadia, "Application Security Internship", "Northshore Data Lab",
                "Review web application security, document findings, and improve secure development practices.",
                "Tangier", "STAGE", "Linux, Python, OWASP, Networking");

        // 3. Connections: preserve existing status when restarted.
        connection(adam, sara, ConnectionStatus.ACCEPTED);
        connection(adam, youssef, ConnectionStatus.ACCEPTED);
        connection(adam, salma, ConnectionStatus.PENDING);
        connection(mehdi, adam, ConnectionStatus.PENDING);
        connection(sara, imane, ConnectionStatus.ACCEPTED);
        connection(salma, nadia, ConnectionStatus.ACCEPTED);
        connection(lina, imane, ConnectionStatus.ACCEPTED);
        connection(omar, adam, ConnectionStatus.ACCEPTED);
        connection(nour, mehdi, ConnectionStatus.ACCEPTED);
        connection(hamza, adam, ConnectionStatus.PENDING);
        connection(omar, sara, ConnectionStatus.PENDING);
        connection(nour, nadia, ConnectionStatus.PENDING);

        // 4. Applications: cover all three statuses.
        application(backend, adam, ApplicationStatus.PENDING);
        application(backend, omar, ApplicationStatus.ACCEPTED);
        application(backend, hamza, ApplicationStatus.REJECTED);
        application(cloud, mehdi, ApplicationStatus.ACCEPTED);
        application(cloud, adam, ApplicationStatus.PENDING);
        application(fullstack, omar, ApplicationStatus.PENDING);
        application(frontend, sara, ApplicationStatus.ACCEPTED);
        application(mobile, lina, ApplicationStatus.PENDING);
        application(ui, sara, ApplicationStatus.PENDING);
        application(ai, salma, ApplicationStatus.ACCEPTED);
        application(data, salma, ApplicationStatus.PENDING);
        application(security, nour, ApplicationStatus.REJECTED);

        // 5. Conversations and message history: two read and two unread messages each.
        conversation(adam, youssef,
                "Hello, I am interested in the Java backend internship.",
                "Thanks for reaching out! Have you worked with Spring Boot?",
                "Yes, I have built a REST API with PostgreSQL.",
                "Great, please submit your application through ProConnect.");
        conversation(adam, sara,
                "Hi Sara, how is your frontend project going?",
                "Pretty well! I am working on reusable React components.",
                "Nice. Let me know if you need help with API integration.",
                "Thanks! I will send you the API requirements.");
        conversation(sara, imane,
                "Hello, I saw your React internship posting.",
                "Hi Sara! We are looking for someone familiar with TypeScript.",
                "I have used it in several academic projects.",
                "Perfect. We will review your profile.");
        conversation(salma, nadia,
                "Hello, I am interested in your machine learning internship.",
                "Thanks! What kind of models have you worked with?",
                "I recently built a text classification model in Python.",
                "That sounds relevant to our project.");
        conversation(lina, imane,
                "Hi, is the Android internship still available?",
                "Yes, we are currently reviewing applications.",
                "I have experience with Java and Room.",
                "Excellent. Please include your projects in your profile.");
    }

    private User user(String username, String firstName, String lastName, Role role) {
        String email = username + "@proconnect.example";
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseGet(() -> userRepository.save(new User(
                        firstName, lastName, email, role,
                        passwordEncoder.encode(demoPassword)
                )));
        if (user.getRole() != role) {
            throw new IllegalStateException("Unexpected role for demo account: " + email);
        }
        return user;
    }

    private User student(String username, String firstName, String lastName,
                         String location, String headline, String fieldOfStudy,
                         String... skills) {
        User user = user(username, firstName, lastName, Role.STUDENT);
        ensureProfile(user, headline,
                "Engineering student interested in " + fieldOfStudy
                        + ". Looking for opportunities to develop practical skills and contribute to a team.",
                location, Arrays.asList(skills),
                List.of(new EducationDto(id(), "Demo School of Engineering",
                        "Engineering Degree", fieldOfStudy, "2022-09-01", "2027-06-30")),
                List.of(new ExperienceDto(id(), "University Project Lab",
                        "Student Project Developer", "2025-09-01", "2026-06-30", false,
                        "Developed a team project using " + String.join(", ", skills) + ".")));
        return user;
    }

    private User recruiter(String username, String firstName, String lastName,
                           String location, String organization) {
        User user = user(username, firstName, lastName, Role.RECRUITER);
        ensureProfile(user, "Technical Recruiter at " + organization,
                "Recruiting engineering students and junior technology talent.", location,
                List.of("Technical Recruitment", "Talent Acquisition", "Interviewing"),
                List.of(new EducationDto(id(), "Demo Business School",
                        "Master's Degree", "Human Resources", "2016-09-01", "2021-06-30")),
                List.of(new ExperienceDto(id(), organization, "Technical Recruiter",
                        "2022-01-01", null, true, "Manage technical hiring and internship applications.")));
        return user;
    }

    private void ensureProfile(User user, String headline, String bio, String location,
                               List<String> skills, List<EducationDto> education,
                               List<ExperienceDto> experiences) {
        if (profileRepository.findByUserEmail(user.getEmail()).isPresent()) {
            return;
        }
        List<SkillDto> skillDtos = skills.stream()
                .map(name -> new SkillDto(id(), name)).toList();
        profileRepository.save(Profile.builder()
                .user(user)
                .headline(headline)
                .bio(bio)
                .location(location)
                .skills(new ArrayList<>(skillDtos))
                .education(new ArrayList<>(education))
                .experiences(new ArrayList<>(experiences))
                .build());
    }

    private Opportunity opportunity(User recruiter, String title, String organization,
                                    String description, String location, String type, String skills) {
        return opportunityRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(o -> o.getRecruiter() != null
                        && o.getRecruiter().getId().equals(recruiter.getId())
                        && title.equals(o.getTitle()))
                .findFirst()
                .orElseGet(() -> opportunityRepository.save(new Opportunity(
                        title, organization, description, location, type, skills, recruiter)));
    }

    private void connection(User sender, User receiver, ConnectionStatus status) {
        if (!connectionRepository.existsBySenderAndReceiver(sender, receiver)
                && !connectionRepository.existsBySenderAndReceiver(receiver, sender)) {
            connectionRepository.save(new Connection(sender, receiver, status));
        }
    }

    private void application(Opportunity opportunity, User applicant, ApplicationStatus status) {
        if (!applicationRepository.existsByOpportunityAndApplicant(opportunity, applicant)) {
            Application application = new Application(opportunity, applicant);
            application.setStatus(status);
            applicationRepository.save(application);
        }
    }

    private void conversation(User first, User second, String... contents) {
        // Same UUID ordering as MessageService.findOrCreateConversation().
        User participantOne = first.getId().compareTo(second.getId()) < 0 ? first : second;
        User participantTwo = participantOne.getId().equals(first.getId()) ? second : first;
        Conversation conversation = conversationRepository
                .findByParticipantOneAndParticipantTwo(participantOne, participantTwo)
                .orElseGet(() -> conversationRepository.save(new Conversation(participantOne, participantTwo)));

        List<Message> existing = messageRepository.findByConversationOrderByCreatedAtAsc(conversation);
        for (int i = 0; i < contents.length; i++) {
            User sender = i % 2 == 0 ? first : second;
            User recipient = i % 2 == 0 ? second : first;
            String content = contents[i];
            boolean alreadyExists = existing.stream().anyMatch(message ->
                    message.getSender().getId().equals(sender.getId())
                            && message.getContent().equals(content));
            if (!alreadyExists) {
                Message message = new Message(conversation, sender, recipient, content);
                if (i < 2) {
                    message.markRead();
                }
                messageRepository.save(message);
            }
        }
    }

    private String id() {
        return UUID.randomUUID().toString();
    }
}
