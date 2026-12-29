package com.mycity.runwal.identity.interfaces.rest;

import com.mycity.runwal.identity.application.command.SetStaffTowersCommand;
import com.mycity.runwal.identity.application.service.RoleService;
import com.mycity.runwal.identity.interfaces.rest.UserDirectoryController.StaffTowersResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Where a staff member works: PUT .../users/3/towers with {"towerIds": [3, 7]}; an empty list means all towers. */
@RestController
@RequestMapping("/societies/{societyId}/users/{userId}/towers")
class StaffTowersController {

    private final RoleService roleService;

    StaffTowersController(RoleService roleService) {
        this.roleService = roleService;
    }

    @PutMapping
    ResponseEntity<StaffTowersResponse> set(@PathVariable long societyId, @PathVariable long userId,
                                            @Valid @RequestBody TowersRequest request) {
        return ResponseEntity.of(roleService.setStaffTowers(
                new SetStaffTowersCommand(societyId, userId, request.towerIds())).map(StaffTowersResponse::from));
    }

    record TowersRequest(@NotNull List<@NotNull @Positive Long> towerIds) {
    }
}
