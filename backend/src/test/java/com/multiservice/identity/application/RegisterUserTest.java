package com.multiservice.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import com.multiservice.identity.domain.Email;
import com.multiservice.identity.domain.EmailAlreadyRegistered;
import com.multiservice.identity.domain.InvalidEmail;
import com.multiservice.identity.domain.PasswordHasher;
import com.multiservice.identity.domain.Role;
import com.multiservice.identity.domain.User;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

class RegisterUserTest {

    private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
    private static final Email EMAIL = Email.of("alice@example.com");
    private static final RegisterUserCommand COMMAND =
        new RegisterUserCommand("  Alice@Example.COM ", "secret123", "Alice Smith");

    private UserRepository users;
    private FakePasswordHasher hasher;
    private RegisterUser registerUser;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        hasher = new FakePasswordHasher();
        registerUser = new RegisterUser(users, hasher, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void savesAnActiveClientAndReturnsItsId() {
        UUID id = registerUser.handle(COMMAND);

        User saved = savedUser();
        assertEquals(saved.id(), id);
        assertTrue(saved.canLogIn());
        assertTrue(saved.hasRole(Role.CLIENT));
        assertFalse(saved.hasRole(Role.TECHNICIAN));
        assertFalse(saved.hasRole(Role.ADMIN));
        assertThat(saved)
            .extracting("email", "fullName", "createdAt", "updatedAt")
            .containsExactly(EMAIL, "Alice Smith", NOW, NOW);
    }

    @Test
    void storesTheHashInsteadOfTheRawPassword() {
        registerUser.handle(COMMAND);

        User saved = savedUser();
        assertThat(saved).extracting("passwordHash").isEqualTo("hashed:secret123");
        assertTrue(saved.passwordMatches("secret123", hasher));
        assertFalse(saved.passwordMatches("wrong-password", hasher));
    }

    @Test
    void rejectsAnEmailThatIsAlreadyRegistered() {
        when(users.existsByEmail(EMAIL)).thenReturn(true);

        assertThrows(EmailAlreadyRegistered.class, () -> registerUser.handle(COMMAND));

        verify(users, never()).saveAndFlush(any());
        assertEquals(0, hasher.hashCalls);
    }

    @Test
    void translatesTheUniqueEmailViolationWhenLosingTheRace() {
        when(users.saveAndFlush(any())).thenThrow(violationOf("users_email_uq"));

        assertThrows(EmailAlreadyRegistered.class, () -> registerUser.handle(COMMAND));
    }

    @Test
    void rethrowsViolationsOfOtherConstraints() {
        DataIntegrityViolationException violation = violationOf("users_purged_has_date");
        when(users.saveAndFlush(any())).thenThrow(violation);

        DataIntegrityViolationException thrown =
            assertThrows(DataIntegrityViolationException.class, () -> registerUser.handle(COMMAND));

        assertSame(violation, thrown);
    }

    @Test
    void rejectsAnInvalidEmailBeforeUsingTheRepository() {
        var command = new RegisterUserCommand("not-an-email", "secret123", "Alice Smith");

        assertThrows(InvalidEmail.class, () -> registerUser.handle(command));

        verifyNoInteractions(users);
        assertEquals(0, hasher.hashCalls);
    }

    private User savedUser() {
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    private static DataIntegrityViolationException violationOf(String constraintName) {
        var cause = new ConstraintViolationException("violation", new SQLException("violation"), constraintName);
        return new DataIntegrityViolationException("violation", cause);
    }

    private static final class FakePasswordHasher implements PasswordHasher {
        private int hashCalls;

        @Override
        public String hash(String rawPassword) {
            hashCalls++;
            return "hashed:" + rawPassword;
        }

        @Override
        public boolean matches(String rawPassword, String storedHash) {
            return storedHash.equals("hashed:" + rawPassword);
        }
    }
}
