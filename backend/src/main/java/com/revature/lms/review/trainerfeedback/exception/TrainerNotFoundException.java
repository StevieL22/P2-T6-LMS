package com.revature.lms.review.trainerfeedback.exception;

import com.revature.lms.review.exception.ReviewException;
import org.springframework.http.HttpStatus;

/** 404 TRAINER_NOT_FOUND. */
public class TrainerNotFoundException extends ReviewException {

    public TrainerNotFoundException(Long trainerId) {
        super(HttpStatus.NOT_FOUND, "TRAINER_NOT_FOUND", "Trainer " + trainerId + " was not found");
    }
}
