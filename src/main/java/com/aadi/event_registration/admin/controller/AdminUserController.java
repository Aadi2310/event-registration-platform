package com.aadi.event_registration.admin.controller;

import com.aadi.event_registration.admin.dto.AdminUserResponse;
import com.aadi.event_registration.admin.dto.BanUserRequest;
import com.aadi.event_registration.admin.service.AdminUserService;
import com.aadi.event_registration.common.dto.PageResponse;
import com.aadi.event_registration.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {
    private final AdminUserService service;

    @GetMapping
    public PageResponse<AdminUserResponse> list(@RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return service.list(query, page, size);
    }

    @PatchMapping("/{id}/ban")
    public AdminUserResponse ban(@PathVariable Long id, @Valid @RequestBody BanUserRequest request,
                                 @AuthenticationPrincipal CustomUserDetails principal) {
        return service.ban(principal.getId(), id, request);
    }

    @DeleteMapping("/{id}/ban")
    public AdminUserResponse unban(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        return service.unban(principal.getId(), id);
    }
}
