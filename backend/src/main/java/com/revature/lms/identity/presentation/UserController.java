package com.revature.lms.identity.presentation;

import com.revature.lms.identity.application.dto.ChangeUserRoleRequest;
import com.revature.lms.identity.application.dto.UpdateUserProfileRequest;
import com.revature.lms.identity.application.dto.UserProfileResponse;
import com.revature.lms.identity.application.dto.UpdateAccountStatusRequest;
import com.revature.lms.identity.application.service.UserService;
import com.revature.lms.identity.security.LmsUserPrincipal;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserProfileResponse> getAllUsers() {
        return userService.getAllUsers();
    }

    @GetMapping("/me")
    public UserProfileResponse getMyProfile(
            @AuthenticationPrincipal LmsUserPrincipal principal
    ) {
        return userService.getUserProfile(principal.userId());
    }

    @PutMapping("/me")
    public UserProfileResponse updateMyProfile(
            @AuthenticationPrincipal LmsUserPrincipal principal,
            @Valid @RequestBody UpdateUserProfileRequest request
    ) {
        return userService.updateUserProfile(
                principal.userId(),
                request
        );
    }

    @PatchMapping("/{userId}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public UserProfileResponse changeUserRole(
            @PathVariable Long userId,
            @Valid @RequestBody ChangeUserRoleRequest request
    ) {
        return userService.changeUserRole(userId, request.role());
    }

    @PatchMapping("/{userId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public UserProfileResponse changeAccountStatus(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateAccountStatusRequest request,
            @AuthenticationPrincipal LmsUserPrincipal principal
    ) {
        return userService.changeAccountStatus(
                userId,
                request.active(),
                principal.userId()
        );
    }
}
