package com.campus360.security;

import com.campus360.entity.Role;
import com.campus360.entity.User;
import com.campus360.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        List<String> roles = user.getRoles().stream().map(Role::getName).toList();
        if (roles.isEmpty()) {
            roles = List.of("ADMIN".equalsIgnoreCase(user.getUserType()) ? "ROLE_ADMIN" : "ROLE_STAFF");
        }
        return new AuthenticatedPrincipal(
            AuthenticatedPrincipal.Scope.STAFF,
            user.getId(),
            user.getEmail(),
            user.getName(),
            user.getUserType(),
            user.getPasswordHash(),
            Boolean.TRUE.equals(user.getIsActive()),
            roles
        );
    }
}
