package com.mycity.runwal.complaint.interfaces.rest;

import com.mycity.runwal.complaint.application.command.RateComplaintCommand;
import com.mycity.runwal.complaint.application.query.ComplaintRatingView;
import com.mycity.runwal.complaint.application.query.GetComplaintQuery;
import com.mycity.runwal.complaint.application.query.StaffRatingView;
import com.mycity.runwal.complaint.application.service.ComplaintRatingService;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** How well residents say the work was done. */
@RestController
@RequestMapping("/societies/{societyId}")
class ComplaintRatingController {

    private final ComplaintRatingService service;

    ComplaintRatingController(ComplaintRatingService service) {
        this.service = service;
    }

    /** The person who raised it rates the work, or changes their rating. */
    @PutMapping("/complaints/{complaintId}/rating")
    ResponseEntity<RatingResponse> rate(@PathVariable long societyId, @PathVariable long complaintId,
                                        @Valid @RequestBody RateComplaintRequest request) {
        return ResponseEntity.of(service.rate(
                new RateComplaintCommand(societyId, complaintId, request.stars(), request.comment()))
                .map(RatingResponse::of));
    }

    @GetMapping("/complaints/{complaintId}/rating")
    ResponseEntity<RatingResponse> rating(@PathVariable long societyId, @PathVariable long complaintId) {
        return ResponseEntity.of(service.ratingOf(new GetComplaintQuery(societyId, complaintId))
                .map(RatingResponse::of));
    }

    /** The averages, for everyone in the society. */
    @GetMapping("/staff-ratings")
    List<StaffRatingResponse> staffRatings(@PathVariable long societyId) {
        return service.staffRatings(societyId).stream().map(StaffRatingResponse::of).toList();
    }

    record RatingResponse(Integer stars, String comment, Instant ratedAt, boolean mayRate) {
        static RatingResponse of(ComplaintRatingView view) {
            return new RatingResponse(view.stars(), view.comment(), view.ratedAt(), view.mayRate());
        }
    }

    record StaffRatingResponse(long staffId, double averageStars, int ratings) {
        static StaffRatingResponse of(StaffRatingView view) {
            return new StaffRatingResponse(view.staffId(), view.averageStars(), view.ratings());
        }
    }
}
