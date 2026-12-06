package com.mohamedbenzraidi.proconnect.messaging;

import com.mohamedbenzraidi.proconnect.security.JwtAuthenticator;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private final JwtAuthenticator jwtAuthenticator;


    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel){
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(
                message,
                StompHeaderAccessor.class
        );

        if(accessor == null){
            throw new AccessDeniedException("Invalid STOMP frame");
        }

        StompCommand command = accessor.getCommand();

        if(command == null){
            return message;
        }

        switch (command){
            case CONNECT, STOMP -> {
                String header = accessor.getFirstNativeHeader("Authorization");

                if(header == null || !header.startsWith("Bearer ")){
                    throw new BadCredentialsException("Missing JWT");
                }

                Authentication authentication = jwtAuthenticator.authenticate(header.substring(7));

                accessor.setUser(authentication);
            }

            case SUBSCRIBE -> {
                requireAuthentication(accessor);

                if(!"/user/queue/messages".equals(accessor.getDestination())){
                    throw new AccessDeniedException(
                            "Unauthorized subscription"
                    );
                }
            }

            case SEND -> throw new AccessDeniedException(
                    "Use the REST API to send messages"
            );

            case UNSUBSCRIBE -> requireAuthentication(accessor);

            case DISCONNECT -> {

            }

            default -> throw new AccessDeniedException(
                    "Unsupported STOMP command"
            );
        }

        return message;

    }

    private void requireAuthentication(StompHeaderAccessor accessor){
        if(!(accessor.getUser() instanceof Authentication auth) || !auth.isAuthenticated()){
            throw new AccessDeniedException(
                    "Unauthenticated user"
            );
        }
    }




}
