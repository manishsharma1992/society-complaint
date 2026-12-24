package com.mycity.runwal.complaint.domain.service;

import com.mycity.runwal.complaint.domain.model.actor.Actor;
import com.mycity.runwal.complaint.domain.model.complaint.Complaint;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintLocation;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintScope;
import com.mycity.runwal.shared.ddd.annotation.DomainService;
import com.mycity.runwal.shared.id.FlatId;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import java.util.Set;

/**
 * Who may do what with complaints. Managers are the society admin and the tower admin of the complaint's tower.
 * Every rule needs an active account.
 */
@DomainService
public class ComplaintAccessPolicy {

    /** People raise complaints where they live: their own flats, and residents the common areas. Staff fix, not raise. */
    public boolean mayRaise(Actor actor, SocietyId societyId, ComplaintLocation location, Set<FlatId> actorFlats) {
        if (!actor.active() || !actor.belongsTo(societyId)) {
            return false;
        }
        return location.scope() == ComplaintScope.COMMON_AREA ? actor.isResidentOf(societyId)
                : actorFlats.contains(location.flatId());
    }

    /** Admins and staff see everything; residents see their flats', their own and all common-area complaints. */
    public boolean maySee(Actor actor, Complaint complaint, Set<FlatId> actorFlats) {
        if (!actor.active()) {
            return false;
        }
        if (actor.worksIn(complaint.societyId())) {
            return true;
        }
        ComplaintLocation location = complaint.location();
        return actor.belongsTo(complaint.societyId()) && (actor.is(complaint.raisedBy())
                || location.scope() == ComplaintScope.COMMON_AREA || actorFlats.contains(location.flatId()));
    }

    /** Admins see the whole list; everyone else gets the filtered list (see {@link #maySee}). */
    public boolean maySeeAll(Actor actor, SocietyId societyId) {
        return actor.active() && actor.worksIn(societyId);
    }

    public boolean mayAssignOrReject(Actor actor, Complaint complaint) {
        return actor.active() && manages(actor, complaint);
    }

    /** Starting, estimating and resolving is done by the assigned staff member (or a manager). */
    public boolean mayWorkOn(Actor actor, Complaint complaint) {
        return actor.active()
                && (complaint.assignedTo().map(actor::is).orElse(false) || manages(actor, complaint));
    }

    /** Closing confirms the fix: the person who raised it, or a manager. */
    public boolean mayClose(Actor actor, Complaint complaint) {
        return actor.active() && (actor.is(complaint.raisedBy()) || manages(actor, complaint));
    }

    /** Only the person who raised it says how well it was done, and nobody rates their own work. */
    public boolean mayRate(Actor actor, Complaint complaint) {
        return actor.active() && actor.is(complaint.raisedBy()) && !isAssignee(actor, complaint);
    }

    /** The one who gave it and the managers; never the staff member it is about, even if they manage the tower. */
    public boolean maySeeRating(Actor actor, Complaint complaint) {
        return mayRate(actor, complaint)
                || actor.active() && manages(actor, complaint) && !isAssignee(actor, complaint);
    }

    /** Everyone in the society sees the averages. */
    public boolean maySeeStaffRatings(Actor actor, SocietyId societyId) {
        return actor.active() && (actor.belongsTo(societyId) || actor.worksIn(societyId));
    }

    private static boolean isAssignee(Actor actor, Complaint complaint) {
        return complaint.assignedTo().map(actor::is).orElse(false);
    }

    /** Whoever may see a complaint may talk about it (e.g. "same problem in my flat" on a common-area complaint). */
    public boolean mayComment(Actor actor, Complaint complaint, Set<FlatId> actorFlats) {
        return maySee(actor, complaint, actorFlats);
    }

    public boolean mayAddPhoto(Actor actor, Complaint complaint) {
        return actor.active() && (actor.is(complaint.raisedBy())
                || complaint.assignedTo().map(actor::is).orElse(false) || manages(actor, complaint));
    }

    /**
     * Everyone's performance in the staff report: the society admin for any tower or all towers, a tower admin
     * only for their own tower ({@code towerId} must be given).
     */
    public boolean maySeeStaffReport(Actor actor, SocietyId societyId, TowerId towerId) {
        return actor.active() && actor.manages(societyId, towerId);
    }

    /** Staff see their own row of the staff report (and nobody else's). */
    public boolean maySeeOwnStaffReport(Actor actor, SocietyId societyId) {
        return actor.active() && actor.isStaffIn(societyId);
    }

    /** The monthly reports hold staff names and hours: only the society admin sees and decides where they go. */
    public boolean mayManageReportMailboxes(Actor actor, SocietyId societyId) {
        return actor.active() && actor.manages(societyId, null);
    }

    /** Automatic assignment and who handles which categories are the society admin's to decide. */
    public boolean mayManageAssignment(Actor actor, SocietyId societyId) {
        return actor.active() && actor.manages(societyId, null);
    }

    /** Admins see who handles which categories. */
    public boolean maySeeAssignment(Actor actor, SocietyId societyId) {
        return actor.active() && (actor.manages(societyId, null) || actor.worksIn(societyId) && !actor.isStaffIn(societyId));
    }

    private static boolean manages(Actor actor, Complaint complaint) {
        return actor.manages(complaint.societyId(), complaint.location().towerId());
    }
}
