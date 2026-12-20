package com.multiservice.identity.infrastructure;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.multiservice.identity.domain.PasswordHasher;

@Component
class SpringPasswordHasher implements PasswordHasher{
    private final PasswordEncoder encoder;

    SpringPasswordHasher(PasswordEncoder encoder) {this.encoder = encoder;}

    public String hash(String raw)                  {return encoder.encode(raw);}
    public boolean matches(String raw, String hash) {return encoder.matches(raw, hash);}
}
