package com.campus.career.reminder;

import java.util.List;
import java.util.Optional;

public interface InterviewRepository {

    /** Insert when the ID is null, otherwise update the existing interview. */
    Interview save(Interview interview);

    Optional<Interview> findById(String interviewId);

    /** Acquire the interview row lock within the caller's edit transaction. */
    default Optional<Interview> findByIdForUpdate(String interviewId) {
        return findById(interviewId);
    }

    List<Interview> findByStudent(String studentId);
}
