package com.mycity.runwal.identity.interfaces.rest;

import com.mycity.runwal.identity.application.command.SetTradeCommand;
import com.mycity.runwal.identity.application.service.RoleService;
import com.mycity.runwal.identity.interfaces.rest.UserDirectoryController.UserNameResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** What a staff member does: PUT .../users/3/trade with {"trade": "PLUMBER"}, or null to take it away. */
@RestController
@RequestMapping("/societies/{societyId}/users/{userId}/trade")
class TradeController {

    private final RoleService roleService;

    TradeController(RoleService roleService) {
        this.roleService = roleService;
    }

    @PutMapping
    ResponseEntity<UserNameResponse> set(@PathVariable long societyId, @PathVariable long userId,
                                         @RequestBody TradeRequest request) {
        return ResponseEntity.of(roleService.setTrade(new SetTradeCommand(societyId, userId, request.trade()))
                .map(UserNameResponse::from));
    }

    record TradeRequest(String trade) {
    }
}
