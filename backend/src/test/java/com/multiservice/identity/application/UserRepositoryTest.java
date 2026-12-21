package com.multiservice.identity.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import com.multiservice.TestcontainersConfiguration;
import com.multiservice.identity.domain.Email;
import com.multiservice.identity.domain.Role;
import com.multiservice.identity.domain.User;

import jakarta.persistence.EntityManager;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class UserRepositoryTest {
    private static final Instant NOW = Instant.parse("2026-12-21T10:00:00Z");

    @Autowired
    private UserRepository users;
    @Autowired
    private EntityManager entityManager;

    @Test
    void savesAndReloadsAUserWithItsClientRole() {
        User user = User.create(Email.of("alice@example.com"), "hashed:secret", "Alice Smith", NOW);
        users.saveAndFlush(user);
        entityManager.clear();

        User reloaded = users.findById(user.id()).orElseThrow();

        assertEquals(user.id(), reloaded.id());
        assertTrue(reloaded.canLogIn());
        assertTrue(reloaded.hasRole(Role.CLIENT));
        assertFalse(reloaded.hasRole(Role.ADMIN));
    }


    @Test
    void existsByEmailIsTrueOnlyForRegisteredEmails() {
        users.saveAndFlush(User.create(Email.of("alice@example.com"), "hashed:secret", "Alice Smith", NOW));

        assertTrue(users.existsByEmail(Email.of("ALICE@example.com")));
        assertFalse(users.existsByEmail(Email.of("bob@example.com")));
    }

    @Test
    void rejectsASecondUserWithTheSameEmail() {
        users.saveAndFlush(User.create(Email.of("alice@example.com"), "hashed:secret", "Alice Smith", NOW));
        User duplicate = User.create(Email.of("alice@example.com"), "hashed:other", "Another Alice", NOW);

        assertThrows(DataIntegrityViolationException.class, () -> users.saveAndFlush(duplicate));
    }
}
