package com.mycity.runwal.identity.interfaces.rest;

import com.mycity.runwal.identity.application.command.SetCommitteeTitleCommand;
import com.mycity.runwal.identity.application.service.RoleService;
import com.mycity.runwal.identity.interfaces.rest.UserDirectoryController.UserNameResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Who is on the society's committee: PUT .../users/4/committee with {"title": "CHAIRMAN"}, or null to take it away. */
@RestController
@RequestMapping("/societies/{societyId}/users/{userId}/committee")
class CommitteeController {

    private final RoleService roleService;

    CommitteeController(RoleService roleService) {
        this.roleService = roleService;
    }

    @PutMapping
    ResponseEntity<UserNameResponse> set(@PathVariable long societyId, @PathVariable long userId,
                                         @RequestBody TitleRequest request) {
        return ResponseEntity.of(roleService.setCommitteeTitle(
                new SetCommitteeTitleCommand(societyId, userId, request.title())).map(UserNameResponse::from));
    }

    record TitleRequest(String title) {
    }
}
