package com.mycity.runwal.identity.interfaces.rest;

import com.mycity.runwal.identity.application.query.StaffTowersView;
import com.mycity.runwal.identity.application.query.UserNameView;
import com.mycity.runwal.identity.application.query.UserNamesQuery;
import com.mycity.runwal.identity.application.query.UsersWithRoleQuery;
import com.mycity.runwal.identity.application.service.UserDirectoryService;
import com.mycity.runwal.shared.id.SocietyId;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Names of the society's people: GET .../users?ids=4,3 (names for complaints and comments)
 * or GET .../users/tower-admins (who manages which tower)
 * or GET .../users/staff-towers (which towers each staff member works in)
 * or GET .../users?role=STAFF (whom to assign), with &name=mee only those whose name comes closest. Never returns phone numbers.
 */
@RestController
@RequestMapping("/societies/{societyId}/users")
class UserDirectoryController {

    private final UserDirectoryService directory;

    UserDirectoryController(UserDirectoryService directory) {
        this.directory = directory;
    }

    @GetMapping
    ResponseEntity<List<UserNameResponse>> users(@PathVariable long societyId,
                                                 @RequestParam(required = false) List<Long> ids,
                                                 @RequestParam(required = false) String role,
                                                 @RequestParam(required = false) String name) {
        if ((ids == null) == (role == null)) {
            return ResponseEntity.badRequest().build();
        }
        List<UserNameView> found = ids != null
                ? directory.names(new UserNamesQuery(societyId, ids))
                : directory.withRole(new UsersWithRoleQuery(societyId, role, name));
        return ResponseEntity.ok(found.stream().map(UserNameResponse::from).toList());
    }

    @GetMapping("/tower-admins")
    List<TowerAdminResponse> towerAdmins(@PathVariable long societyId) {
        return directory.towerAdmins(new SocietyId(societyId)).stream()
                .map(view -> new TowerAdminResponse(view.towerId(), UserNameResponse.from(view.user()))).toList();
    }

    @GetMapping("/staff-towers")
    List<StaffTowersResponse> staffTowers(@PathVariable long societyId) {
        return directory.staffTowers(new SocietyId(societyId)).stream().map(StaffTowersResponse::from).toList();
    }

    /** No tower IDs: all towers. */
    record StaffTowersResponse(UserNameResponse user, List<Long> towerIds) {

        static StaffTowersResponse from(StaffTowersView view) {
            return new StaffTowersResponse(UserNameResponse.from(view.user()), view.towerIds());
        }
    }

    record TowerAdminResponse(long towerId, UserNameResponse user) {
    }

    record UserNameResponse(long id, String name, String committeeTitle, String trade, boolean societyAdmin,
                            boolean towerAdmin) {

        static UserNameResponse from(UserNameView view) {
            return new UserNameResponse(view.id(), view.name(), view.committeeTitle(), view.trade(),
                    view.societyAdmin(), view.towerAdmin());
        }
    }
}
