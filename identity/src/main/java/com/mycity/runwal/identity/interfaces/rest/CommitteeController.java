package com.mycity.runwal.identity.interfaces.rest;

import com.mycity.runwal.identity.application.command.SetCommitteeTitleCommand;
import com.mycity.runwal.identity.application.service.RoleService;
import com.mycity.runwal.identity.application.service.UserDirectoryService;
import com.mycity.runwal.identity.interfaces.rest.UserDirectoryController.UserNameResponse;
import com.mycity.runwal.shared.id.SocietyId;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Who is on the society's committee: GET .../committee, and PUT .../users/4/committee with {"title": "CHAIRMAN"}, or null to take it away. */
@RestController
@RequestMapping("/societies/{societyId}")
class CommitteeController {

    private final RoleService roleService;
    private final UserDirectoryService directory;

    CommitteeController(RoleService roleService, UserDirectoryService directory) {
        this.roleService = roleService;
        this.directory = directory;
    }

    @GetMapping("/committee")
    List<UserNameResponse> committee(@PathVariable long societyId) {
        return directory.committee(new SocietyId(societyId)).stream().map(UserNameResponse::from).toList();
    }

    @PutMapping("/users/{userId}/committee")
    ResponseEntity<UserNameResponse> set(@PathVariable long societyId, @PathVariable long userId,
                                         @RequestBody TitleRequest request) {
        return ResponseEntity.of(roleService.setCommitteeTitle(
                new SetCommitteeTitleCommand(societyId, userId, request.title())).map(UserNameResponse::from));
    }

    record TitleRequest(String title) {
    }
}
