package bg.cinemacircle.integration;

import bg.cinemacircle.dto.request.UpdateProfileRequest;
import bg.cinemacircle.dto.request.UserStatusRequest;
import bg.cinemacircle.dto.response.UserResponse;
import bg.cinemacircle.exception.ConflictException;
import bg.cinemacircle.exception.ForbiddenOperationException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UserServiceIntegrationTest extends IntegrationTestBase {

    @Test
    void userEditsOwnProfileAndNamesAreSavedInLowerCase() {
        UserResponse response = userService.updateProfile(
                userId, profile("New.Name", "NEW@Example.com"));

        assertEquals("new.name", response.getUsername());
        assertEquals("new@example.com", response.getEmail());
        assertEquals("new.name", userService.getProfile(userId).getUsername());
    }

    @Test
    void usernameOrEmailOfAnotherUserIsRefused() {
        assertThrows(ConflictException.class,
                () -> userService.updateProfile(userId, profile("second", "first@example.com")));
        assertThrows(ConflictException.class,
                () -> userService.updateProfile(userId, profile("first", "SECOND@example.com")));

        UserResponse unchanged = userService.getProfile(userId);
        assertEquals("first", unchanged.getUsername());
        assertEquals("first@example.com", unchanged.getEmail());
    }

    @Test
    void userCanKeepOwnNameWithDifferentCase() {
        UserResponse response = userService.updateProfile(
                userId, profile("FIRST", "first@example.com"));

        assertEquals("first", response.getUsername());
    }

    @Test
    void onlyAnAdminCanListUsers() {
        assertThrows(ForbiddenOperationException.class,
                () -> userService.getUsers(userId, 0, 10));

        List<UserResponse> users = userService.getUsers(adminId, 0, 10);

        assertEquals(3, users.size());
        assertEquals(adminId, users.get(0).getId());
    }

    @Test
    void onlyAnAdminCanDisableAndEnableAUser() {
        assertThrows(ForbiddenOperationException.class,
                () -> userService.setEnabled(userId, otherUserId, status(false)));

        userService.setEnabled(adminId, otherUserId, status(false));
        assertThrows(ForbiddenOperationException.class,
                () -> userService.getProfile(otherUserId));
        assertThrows(ForbiddenOperationException.class,
                () -> ratingService.setRating(otherUserId, movieId, rating(8)));

        userService.setEnabled(adminId, otherUserId, status(true));
        assertEquals("second", userService.getProfile(otherUserId).getUsername());
    }

    private UpdateProfileRequest profile(String username, String email) {
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setUsername(username);
        request.setEmail(email);
        return request;
    }

    private UserStatusRequest status(boolean enabled) {
        UserStatusRequest request = new UserStatusRequest();
        request.setEnabled(enabled);
        return request;
    }
}
