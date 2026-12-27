package com.mohamedbenzraidi.proconnect.connection;

import com.mohamedbenzraidi.proconnect.common.exception.ApiException;
import com.mohamedbenzraidi.proconnect.connection.dto.ConnectionDto;
import com.mohamedbenzraidi.proconnect.connection.dto.UserSearchDto;
import com.mohamedbenzraidi.proconnect.connection.event.ConnectionAcceptedEvent;
import com.mohamedbenzraidi.proconnect.connection.event.ConnectionRequestEvent;
import com.mohamedbenzraidi.proconnect.user.User;
import com.mohamedbenzraidi.proconnect.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ConnectionServiceImpl implements ConnectionService {

    private final ConnectionRepository connectionRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public List<UserSearchDto> searchUsers(String query, String currentLoggedInEmail) {
        User currentUser = userRepository.findByEmailIgnoreCase(currentLoggedInEmail)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));

        // Recherche en SQL direct avec exclusion de l'ID courant
        Map<UUID, ConnectionStatus> connectionStatuses = connectionRepository
                .findValidConnectionsForUser(currentUser)
                .stream()
                .collect(Collectors.toMap(
                        connection -> connection.getSender().getId().equals(currentUser.getId())
                                ? connection.getReceiver().getId()
                                : connection.getSender().getId(),
                        Connection::getStatus,
                        (existingStatus, duplicateStatus) -> existingStatus
                ));

        List<Object[]> searchResult = userRepository.searchUsersWithProfile(query, currentUser.getId());

        return searchResult.stream()
                .map(row -> {
                    User user = (User) row[0];
                    String headline = (String) row[1];
                    String location = (String) row[2];
                    String avatarUrl = (String) row[3];
                    String status = connectionStatuses.get(user.getId()) == null ? null : connectionStatuses.get(user.getId()).name();

                    return UserSearchDto.fromEntity(user, headline, location, avatarUrl, status);
                }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConnectionDto> getConnectionsForUser(String currentLoggedInEmail) {
        User currentUser = userRepository.findByEmailIgnoreCase(currentLoggedInEmail)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));

        // Récupération stricte des connexions impliquant l'utilisateur courant
        List<Connection> connections = connectionRepository.findValidConnectionsForUser(currentUser);

        return connections.stream()
                .map(ConnectionDto::fromEntity)
                .toList();
    }

    @Override
    @Transactional
    public ConnectionDto sendRequest(String senderEmail, UUID receiverId) {
        User sender = userRepository.findByEmailIgnoreCase(senderEmail)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Expéditeur introuvable"));

        User receiver = userRepository.findById(receiverId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Destinataire introuvable"));

        if (sender.getId().equals(receiverId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Vous ne pouvez pas vous envoyer une demande à vous-même");
        }

        boolean alreadyExists = connectionRepository.existsBySenderAndReceiver(sender, receiver)
                || connectionRepository.existsBySenderAndReceiver(receiver, sender);
        if (alreadyExists) {
            throw new ApiException(HttpStatus.CONFLICT, "Une connexion ou demande existe déjà entre ces utilisateurs");
        }

        Connection connection = new Connection(sender, receiver, ConnectionStatus.PENDING);
        Connection saved = connectionRepository.save(connection);

        eventPublisher.publishEvent(
                new ConnectionRequestEvent(
                        receiver.getEmail(),
                        sender.getFirstName() + " " + sender.getLastName(),
                        saved.getId()
                )
        );

        return ConnectionDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public ConnectionDto acceptRequest(UUID connectionId, String currentUserEmail) {
        Connection connection = connectionRepository.findById(connectionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Demande de connexion introuvable"));

        if(!connection.getReceiver().getEmail().equalsIgnoreCase(currentUserEmail)){
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Vous ne pouvez pas accepter cette demande"
            );
        }

        if(connection.getStatus() != ConnectionStatus.PENDING){
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Cette demande a déjà été traitée"
            );
        }

        connection.setStatus(ConnectionStatus.ACCEPTED);
        Connection updated = connectionRepository.save(connection);

        eventPublisher.publishEvent(
                new ConnectionAcceptedEvent(
                        updated.getSender().getEmail(),
                        updated.getReceiver().getFirstName() + " " + updated.getReceiver().getLastName(),
                        updated.getId()
                )
        );


        return ConnectionDto.fromEntity(updated);
    }

    @Override
    @Transactional
    public void removeConnection(UUID connectionId, String currentUserEmail) {
       Connection connection = connectionRepository.findById(connectionId)
               .orElseThrow(() -> new ApiException(
                       HttpStatus.NOT_FOUND,
                       "Connexion introuvable"
               ));

        boolean isSender = connection.getSender().getEmail().equalsIgnoreCase(currentUserEmail);
        boolean isReceiver = connection.getReceiver().getEmail().equalsIgnoreCase(currentUserEmail);

        if(!isSender && !isReceiver){
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Vous ne pouvez pas supprimer cette connexion"
            );
        }



        connectionRepository.delete(connection);
    }
}