package com.multiservice.identity.web;

import java.util.UUID;

import com.multiservice.identity.application.RegisterUserCommand;
import com.multiservice.identity.application.RegisterUser;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final RegisterUser registerUser;

    public AuthController(RegisterUser registerUser){
        this.registerUser = registerUser;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request){
        UUID id = registerUser.handle(
            new RegisterUserCommand(
                request.email(),
                request.password(),
                request.fullName()
            )
        );
        return new RegisterResponse(id);
    }

    public record RegisterResponse(UUID id) {}
}
