package com.mycity.runwal.complaint.application.query;

import com.mycity.runwal.shared.id.UserId;

/**
 * The people a notice about a complaint may go to.
 *
 * @param assignee null while nobody is assigned
 */
public record ComplaintParticipantsView(long complaintId, UserId raisedBy, UserId assignee, String title) {
}
