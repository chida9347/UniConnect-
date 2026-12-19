package com.uniconnect.security;

import com.uniconnect.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final boolean approvalRequired;

    public CustomUserDetailsService(UserRepository userRepository, @Value("${app.approval-required:true}") boolean approvalRequired) {
        this.userRepository = userRepository;
        this.approvalRequired = approvalRequired;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return userRepository.findByEmailIgnoreCase(email)
                .map(user -> UserPrincipal.from(user, !approvalRequired))
                .orElseThrow(() -> new UsernameNotFoundException("No account found for this email"));
    }
}
