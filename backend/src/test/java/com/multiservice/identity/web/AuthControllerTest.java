package com.multiservice.identity.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.contains;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.multiservice.identity.application.RegisterUser;
import com.multiservice.identity.application.RegisterUserCommand;
import com.multiservice.identity.domain.EmailAlreadyRegistered;
import com.multiservice.identity.domain.InvalidEmail;
import com.multiservice.identity.infrastructure.SecurityConfig;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean RegisterUser registerUser;

    private static final String URL = "/api/v1/auth/register";

    @Test
    void validRequestReturns201AndId() throws Exception {
        UUID id = UUID.randomUUID();
        when(registerUser.handle(any())).thenReturn(id);

        mvc.perform(post(URL)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                    "email":"a@example.com",
                    "password":"a-secure-password",
                    "fullName":"Alex Araujo"
                }    
            """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(id.toString()));
    }

    @Test
    void duplicateEmailReturns409() throws Exception {
        when(registerUser.handle(any()))
            .thenThrow(new EmailAlreadyRegistered());

        mvc.perform(post(URL)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                    "email":"a@example.com",
                    "password":"a-secure-password",
                    "fullName":"Alex Araujo"
                }    
            """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"));
    }

    @Test
    void invalidEmailAndShortPasswordReportBothFields() throws Exception {
        mvc.perform(post(URL)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                    "email":"not-an-email",
                    "password":"little",
                    "fullName":"Alex Araujo"
                }   
            """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("email","password")));
            verifyNoInteractions(registerUser);
    }

    @Test
    void invalidEmailFromDomainReturns422() throws Exception {
        when(registerUser.handle(any()))
            .thenThrow(new InvalidEmail());

        mvc.perform(post(URL)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                    "email":"a@localhost",
                    "password":"a-secure-password",
                    "fullName":"Alex Araujo"
                }   
            """))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.code").value("INVALID_EMAIL"));
    }

    @Test
    void passwordWith72AsciiCharactersIsAccepted() throws Exception {
        UUID id = UUID.randomUUID();
        when(registerUser.handle(any())).thenReturn(id);
        String password = "a".repeat(72);

        mvc.perform(post(URL)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                    "email":"a@example.com",
                    "password":"%s",
                    "fullName":"Alex Araujo"
                }   
            """.formatted(password)))
            .andExpect(status().isCreated());
    
        verify(registerUser).handle(new RegisterUserCommand(
            "a@example.com", 
            password, 
            "Alex Araujo")
        );
    }

    @Test
    void passwordWith40ECharactersIsRejected() throws Exception {
        String password = "é".repeat(40);

        mvc.perform(post(URL)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                    "email":"a@example.com",
                    "password":"%s",
                    "fullName":"Alex Araujo"
                }   
            """.formatted(password)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors[*].field", contains("password")));
        verifyNoInteractions(registerUser);

    }
}

