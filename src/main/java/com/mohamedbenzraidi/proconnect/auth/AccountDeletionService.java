package com.mohamedbenzraidi.proconnect.auth;

import com.mohamedbenzraidi.proconnect.common.cache.CacheNames;
import com.mohamedbenzraidi.proconnect.common.exception.ApiException;
import com.mohamedbenzraidi.proconnect.user.User;
import com.mohamedbenzraidi.proconnect.user.UserRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Suppression définitive d'un compte et de tout ce qui lui est lié, dans une seule transaction. */
@Service
@RequiredArgsConstructor
public class AccountDeletionService {

    /** Dans l'ordre des dépendances entre tables. Les vecteurs de recommandation partent avec leur profil ou leur offre. */
    private static final List<String> DELETIONS = List.of(
            "delete from DeviceToken d where d.user.id = :id",
            "delete from Message m where m.sender.id = :id or m.recipient.id = :id",
            "delete from Conversation c where c.participantOne.id = :id or c.participantTwo.id = :id",
            "delete from Connection c where c.sender.id = :id or c.receiver.id = :id",
            "delete from Application a where a.applicant.id = :id"
                    + " or a.opportunity.id in (select o.id from Opportunity o where o.recruiter.id = :id)",
            "delete from Opportunity o where o.recruiter.id = :id",
            "delete from CareerPreference p where p.user.id = :id",
            "delete from Avatar a where a.userId = :id",
            "delete from Profile p where p.user.id = :id",
            "delete from User u where u.id = :id"
    );

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EntityManager entityManager;

    @Caching(evict = {
            @CacheEvict(cacheNames = CacheNames.PROFILES, allEntries = true),
            @CacheEvict(cacheNames = CacheNames.OPPORTUNITIES, allEntries = true),
            @CacheEvict(cacheNames = CacheNames.OPPORTUNITY_DETAILS, allEntries = true)
    })
    @Transactional
    public void delete(UUID userId, String password) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Le mot de passe est incorrect");
        }
        entityManager.clear();
        DELETIONS.forEach(query -> entityManager.createQuery(query).setParameter("id", userId).executeUpdate());
    }
}
