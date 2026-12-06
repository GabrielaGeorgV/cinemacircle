package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.UpdateProfileRequest;
import bg.cinemacircle.dto.request.UserStatusRequest;
import bg.cinemacircle.dto.response.UserResponse;
import bg.cinemacircle.model.enums.Role;
import bg.cinemacircle.service.UserService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.ArgumentCaptor;

import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class UserControllerTest {

    private MockMvc mockMvc;
    private UserService service;
    private LocalValidatorFactoryBean validator;

    private static final Long USER_ID = 3L;
    private static final Long ADMIN_ID = 4L;

    @BeforeEach
    void setUp() {
        service = mock(UserService.class);

        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new UserController(service))
                .setValidator(validator)
                .setCustomArgumentResolvers(
                        new AuthenticationPrincipalArgumentResolver()
                )
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        validator.close();
    }

    private void authenticate(Long userId, Role role) {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject(userId.toString())
                .build();

        JwtAuthenticationToken authentication =
                new JwtAuthenticationToken(
                        jwt,
                        List.of(
                                new SimpleGrantedAuthority(
                                        "ROLE_" + role.name()
                                )
                        )
                );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);
    }

    private UserResponse userResponse(
            Long id,
            String username,
            String email,
            Role role,
            boolean enabled
    ) {
        UserResponse response = new UserResponse();

        response.setId(id);
        response.setUsername(username);
        response.setEmail(email);
        response.setRole(role);
        response.setEnabled(enabled);

        return response;
    }

    // Test 1: Get USER profile

    @Test
    void getProfileShouldReturnCurrentUser() throws Exception {
        authenticate(USER_ID, Role.USER);

        when(service.getProfile(USER_ID))
                .thenReturn(userResponse(
                        USER_ID,
                        "restuser",
                        "restuser@example.test",
                        Role.USER,
                        true
                ));

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.username").value("restuser"))
                .andExpect(
                        jsonPath("$.email")
                                .value("restuser@example.test")
                )
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        verify(service).getProfile(USER_ID);
    }

    // Test 2: Get ADMIN profile

    @Test
    void getProfileShouldReturnCurrentAdmin() throws Exception {
        authenticate(ADMIN_ID, Role.ADMIN);

        when(service.getProfile(ADMIN_ID))
                .thenReturn(userResponse(
                        ADMIN_ID,
                        "restadmin",
                        "restadmin@example.test",
                        Role.ADMIN,
                        true
                ));

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.username").value("restadmin"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.enabled").value(true));

        verify(service).getProfile(ADMIN_ID);
    }

    // Test 3: Update own profile

    @Test
    void updateProfileShouldReturnUpdatedUser() throws Exception {
        authenticate(USER_ID, Role.USER);

        when(service.updateProfile(
                eq(USER_ID),
                any(UpdateProfileRequest.class)
        )).thenReturn(userResponse(
                USER_ID,
                "restuser_updated",
                "restuser.updated@example.test",
                Role.USER,
                true
        ));

        String json = """
                {
                    "username": "restuser_updated",
                    "email": "restuser.updated@example.test"
                }
                """;

        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(
                        jsonPath("$.username")
                                .value("restuser_updated")
                )
                .andExpect(
                        jsonPath("$.email")
                                .value("restuser.updated@example.test")
                )
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.enabled").value(true));

        ArgumentCaptor<UpdateProfileRequest> captor =
                ArgumentCaptor.forClass(UpdateProfileRequest.class);

        verify(service).updateProfile(
                eq(USER_ID),
                captor.capture()
        );

        UpdateProfileRequest request = captor.getValue();

        assertEquals(
                "restuser_updated",
                request.getUsername()
        );

        assertEquals(
                "restuser.updated@example.test",
                request.getEmail()
        );
    }

    // Test 4: ADMIN gets users

    @Test
    void getUsersShouldReturnUserList() throws Exception {
        authenticate(ADMIN_ID, Role.ADMIN);

        when(service.getUsers(ADMIN_ID, 0, 10))
                .thenReturn(List.of(
                        userResponse(
                                USER_ID,
                                "restuser",
                                "restuser@example.test",
                                Role.USER,
                                true
                        ),
                        userResponse(
                                ADMIN_ID,
                                "restadmin",
                                "restadmin@example.test",
                                Role.ADMIN,
                                true
                        )
                ));

        mockMvc.perform(get("/api/admin/users")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(3))
                .andExpect(jsonPath("$[0].role").value("USER"))
                .andExpect(jsonPath("$[1].id").value(4))
                .andExpect(jsonPath("$[1].role").value("ADMIN"));

        verify(service).getUsers(ADMIN_ID, 0, 10);
    }

    // Test 5: Default pagination

    @Test
    void getUsersShouldUseDefaultPagination() throws Exception {
        authenticate(ADMIN_ID, Role.ADMIN);

        when(service.getUsers(ADMIN_ID, 0, 10))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getUsers(ADMIN_ID, 0, 10);
    }

    // Test 6: Custom pagination

    @Test
    void getUsersShouldPassCustomPagination() throws Exception {
        authenticate(ADMIN_ID, Role.ADMIN);

        when(service.getUsers(ADMIN_ID, 2, 5))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/admin/users")
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getUsers(ADMIN_ID, 2, 5);
    }

    // Test 7: ADMIN disables USER

    @Test
    void setEnabledShouldDisableUser() throws Exception {
        authenticate(ADMIN_ID, Role.ADMIN);

        when(service.setEnabled(
                eq(ADMIN_ID),
                eq(USER_ID),
                any(UserStatusRequest.class)
        )).thenReturn(userResponse(
                USER_ID,
                "restuser",
                "restuser@example.test",
                Role.USER,
                false
        ));

        mockMvc.perform(
                        patch(
                                "/api/admin/users/{userId}/status",
                                USER_ID
                        )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "enabled": false
                                        }
                                        """)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.enabled").value(false));

        ArgumentCaptor<UserStatusRequest> captor =
                ArgumentCaptor.forClass(UserStatusRequest.class);

        verify(service).setEnabled(
                eq(ADMIN_ID),
                eq(USER_ID),
                captor.capture()
        );

        assertEquals(
                Boolean.FALSE,
                captor.getValue().getEnabled()
        );
    }

    // Test 8: ADMIN enables USER

    @Test
    void setEnabledShouldEnableUser() throws Exception {
        authenticate(ADMIN_ID, Role.ADMIN);

        when(service.setEnabled(
                eq(ADMIN_ID),
                eq(USER_ID),
                any(UserStatusRequest.class)
        )).thenReturn(userResponse(
                USER_ID,
                "restuser",
                "restuser@example.test",
                Role.USER,
                true
        ));

        mockMvc.perform(
                        patch(
                                "/api/admin/users/{userId}/status",
                                USER_ID
                        )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "enabled": true
                                        }
                                        """)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.enabled").value(true));

        ArgumentCaptor<UserStatusRequest> captor =
                ArgumentCaptor.forClass(UserStatusRequest.class);

        verify(service).setEnabled(
                eq(ADMIN_ID),
                eq(USER_ID),
                captor.capture()
        );

        assertEquals(
                Boolean.TRUE,
                captor.getValue().getEnabled()
        );
    }

    // Test 9: Reject blank username

    @Test
    void updateProfileShouldRejectBlankUsername() throws Exception {
        authenticate(USER_ID, Role.USER);

        String json = """
                {
                    "username": "",
                    "email": "restuser@example.test"
                }
                """;

        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 10: Reject username shorter than 3 characters

    @Test
    void updateProfileShouldRejectShortUsername() throws Exception {
        authenticate(USER_ID, Role.USER);

        String json = """
                {
                    "username": "ab",
                    "email": "restuser@example.test"
                }
                """;

        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 11: Reject invalid username characters

    @Test
    void updateProfileShouldRejectInvalidUsername()
            throws Exception {

        authenticate(USER_ID, Role.USER);

        String json = """
                {
                    "username": "invalid user!",
                    "email": "restuser@example.test"
                }
                """;

        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 12: Reject invalid email

    @Test
    void updateProfileShouldRejectInvalidEmail() throws Exception {
        authenticate(USER_ID, Role.USER);

        String json = """
                {
                    "username": "restuser",
                    "email": "invalid-email"
                }
                """;

        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 13: Reject missing email

    @Test
    void updateProfileShouldRejectMissingEmail() throws Exception {
        authenticate(USER_ID, Role.USER);

        String json = """
                {
                    "username": "restuser"
                }
                """;

        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 14: Reject missing enabled field

    @Test
    void setEnabledShouldRejectMissingEnabled() throws Exception {
        authenticate(ADMIN_ID, Role.ADMIN);

        mockMvc.perform(
                        patch(
                                "/api/admin/users/{userId}/status",
                                USER_ID
                        )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 15: Reject null enabled field

    @Test
    void setEnabledShouldRejectNullEnabled() throws Exception {
        authenticate(ADMIN_ID, Role.ADMIN);

        mockMvc.perform(
                        patch(
                                "/api/admin/users/{userId}/status",
                                USER_ID
                        )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "enabled": null
                                        }
                                        """)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 16: Reject invalid user ID

    @Test
    void setEnabledShouldRejectInvalidUserId() throws Exception {
        authenticate(ADMIN_ID, Role.ADMIN);

        mockMvc.perform(
                        patch("/api/admin/users/invalid-id/status")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "enabled": false
                                        }
                                        """)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }
}