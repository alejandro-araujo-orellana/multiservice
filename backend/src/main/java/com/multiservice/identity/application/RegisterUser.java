package com.multiservice.identity.application;

import java.util.UUID;
import java.time.Clock;

import com.multiservice.identity.domain.User;
import com.multiservice.identity.domain.Email;
import com.multiservice.identity.domain.PasswordHasher;
import com.multiservice.identity.domain.EmailAlreadyRegistered;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional; 

@Service
public class RegisterUser {
    private final UserRepository users;
    private final PasswordHasher hasher;
    private final Clock clock;

    public RegisterUser(UserRepository users, PasswordHasher hasher, Clock clock){
        this.users = users;
        this.hasher = hasher;
        this.clock = clock;
    }

    @Transactional
    public UUID handle(RegisterUserCommand cmd){
        Email email = Email.of(cmd.email());        //1. Validate format -> InvalidEmail
        if(users.existsByEmail(email)){             //2. Normal duplicate -> 409
            throw new EmailAlreadyRegistered();
        }

        var user = User.create(email, hasher.hash(cmd.password()), cmd.fullName(), clock.instant());  //3. Hash only real registrations

        try{
            users.saveAndFlush(user);                           //4. Insert happens now
        }catch(DataIntegrityViolationException ex){             //5. lost the race
            if(isDuplicateEmail(ex)) throw new EmailAlreadyRegistered();
            throw ex;
        }

        return user.id();
    }

    private static boolean isDuplicateEmail(DataIntegrityViolationException ex){
        return ex.getCause() instanceof org.hibernate.exception.ConstraintViolationException cve
            && "users_email_uq".equals(cve.getConstraintName());
    }
}
