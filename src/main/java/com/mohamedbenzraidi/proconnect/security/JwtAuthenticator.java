package com.mohamedbenzraidi.proconnect.security;

import com.mohamedbenzraidi.proconnect.user.UserRepository;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JwtAuthenticator {

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public UsernamePasswordAuthenticationToken authenticate(String token){
        try{
            UUID userId = UUID.fromString(jwtService.extractUserId(token));

            var user = userRepository.findById(userId).orElseThrow(() ->  new BadCredentialsException("User not found"));

            return new UsernamePasswordAuthenticationToken(
                    user,
                    null,
                    user.getAuthorities()
            );
        }catch (JwtException | IllegalArgumentException e){
            throw new BadCredentialsException(
                    "Invalid or expired JWT", e
            );
        }
    }

}
