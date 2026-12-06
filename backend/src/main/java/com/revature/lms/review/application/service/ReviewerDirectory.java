package com.revature.lms.review.application.service;

import java.util.Collection;
import java.util.Map;

/** Display names of reviewers ("First L."), so reviews never expose e-mails. Implemented over M1's users. */
public interface ReviewerDirectory {

    /** Name for every id asked for; unknown users get a neutral name. */
    Map<Long, String> displayNames(Collection<Long> userIds);
}
