package com.mycity.runwal.complaint.application.service;

import com.mycity.runwal.complaint.application.command.RateComplaintCommand;
import com.mycity.runwal.complaint.application.port.CurrentActor;
import com.mycity.runwal.complaint.application.query.ComplaintRatingView;
import com.mycity.runwal.complaint.application.query.GetComplaintQuery;
import com.mycity.runwal.complaint.application.query.StaffRatingView;
import com.mycity.runwal.complaint.domain.model.actor.Actor;
import com.mycity.runwal.complaint.domain.model.complaint.Complaint;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintId;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintRating;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintRepository;
import com.mycity.runwal.complaint.domain.model.complaint.StaffRating;
import com.mycity.runwal.complaint.domain.service.ComplaintAccessPolicy;
import com.mycity.runwal.shared.ddd.annotation.ApplicationService;
import com.mycity.runwal.shared.id.SocietyId;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stars for the work on a complaint. A single rating is never part of the complaint's own view, because staff and
 * other residents can read that; everyone sees only averages.
 */
@ApplicationService
public class ComplaintRatingService {

    private final ComplaintRepository complaints;
    private final ComplaintAccessPolicy accessPolicy;
    private final CurrentActor currentActor;
    private final Clock clock;

    public ComplaintRatingService(ComplaintRepository complaints, ComplaintAccessPolicy accessPolicy,
                                  CurrentActor currentActor, Clock clock) {
        this.complaints = complaints;
        this.accessPolicy = accessPolicy;
        this.currentActor = currentActor;
        this.clock = clock;
    }

    @Transactional
    public Optional<ComplaintRatingView> rate(RateComplaintCommand command) {
        Actor actor = currentActor.actor();
        return find(command.societyId(), command.complaintId()).map(complaint -> {
            if (!accessPolicy.mayRate(actor, complaint)) {
                throw new ActionNotAllowedException("Only the person who raised the complaint can rate the work");
            }
            complaint.rate(command.stars(), command.comment(), clock.instant());
            complaints.save(complaint);
            return view(complaint, actor);
        });
    }

    @Transactional(readOnly = true)
    public Optional<ComplaintRatingView> ratingOf(GetComplaintQuery query) {
        Actor actor = currentActor.actor();
        return find(query.societyId(), query.complaintId()).map(complaint -> {
            if (!accessPolicy.maySeeRating(actor, complaint)) {
                throw new ActionNotAllowedException("Only the person who gave the rating and the admins can see it");
            }
            return view(complaint, actor);
        });
    }

    /** Only staff with enough ratings to show. */
    @Transactional(readOnly = true)
    public List<StaffRatingView> staffRatings(long societyId) {
        SocietyId society = new SocietyId(societyId);
        if (!accessPolicy.maySeeStaffRatings(currentActor.actor(), society)) {
            throw new ActionNotAllowedException("Only people of this society can see its staff's ratings");
        }
        return complaints.averageRatings(society).stream()
                .filter(StaffRating::mayBeShown)
                .map(r -> new StaffRatingView(r.staff().value(), r.averageStars(), r.ratings()))
                .toList();
    }

    private Optional<Complaint> find(long societyId, long complaintId) {
        return complaints.findById(new SocietyId(societyId), new ComplaintId(complaintId));
    }

    private ComplaintRatingView view(Complaint complaint, Actor actor) {
        Optional<ComplaintRating> rating = complaint.rating();
        return new ComplaintRatingView(rating.map(ComplaintRating::stars).orElse(null),
                rating.map(ComplaintRating::comment).orElse(null), rating.map(ComplaintRating::ratedAt).orElse(null),
                accessPolicy.mayRate(actor, complaint) && complaint.canBeRatedAt(clock.instant()));
    }
}
