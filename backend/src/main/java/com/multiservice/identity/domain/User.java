package com.multiservice.identity.domain;

import com.multiservice.shared.Ids;
import com.multiservice.identity.UserRegistered;

import java.util.Objects;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.AbstractAggregateRoot;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(schema = "identity", name = "users")
public class User extends AbstractAggregateRoot<User> {
    @Id private UUID id;
    private Email email;
    private String passwordHash;
    private String fullName;
    private String phone;

    @Enumerated(EnumType.STRING)
    private UserStatus status;

    private Instant deletionRequestedAt;
    private Instant purgedAt;    
    private Instant createdAt;
    private Instant updatedAt;

    @Version
    private Long version;

    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "role")
    @ElementCollection
    @CollectionTable(
        schema = "identity",
        name = "user_roles",
        joinColumns = @JoinColumn(name = "user_id")
    )
    private Map<Role, RoleGrant> roles = new HashMap<>();

    protected User() {}

    public static User create(
        Email email,
        String passwordHash,
        String fullName,
        Instant now
    ){
        var user = new User();

        user.id = Ids.newV7();
        user.email = email;
        user.passwordHash = passwordHash;
        user.fullName = requireNonBlankFullName(fullName);
        user.status = UserStatus.ACTIVE;
        user.createdAt = now;
        user.updatedAt = now;
        user.roles.put(Role.CLIENT, new RoleGrant(now, null));
        user.registerEvent(new UserRegistered(user.id, user.email.value(), now));
        return user;

    }

    private static String requireNonBlankFullName(String fullName){
        if(!Objects.requireNonNull(fullName, "").isBlank()){return fullName;}
        else throw new IllegalArgumentException("Invalid full name format"); 
    }

    public UUID id() {
        return id;
    }

    public boolean canLogIn() {
        return status == UserStatus.ACTIVE;
    }

    public boolean hasRole(Role r) {
        return roles.containsKey(r);
    }

    public boolean passwordMatches(String raw, PasswordHasher hasher){
        return passwordHash != null && hasher.matches(raw, passwordHash);
    }
}
