package com.intuit.gradebook.models;

import com.intuit.gradebook.enums.GradeCategory;
import com.intuit.gradebook.enums.LetterGrade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A single course a student is enrolled in.
 *
 * Grade calculation rules:
 *   1. Category average = mean of (pointsEarned / pointsPossible) across all assignments in that category.
 *   2. Categories with no assignments are excluded.
 *   3. Remaining category weights are re-normalized so they sum to 100% before computing the final grade.
 */
public class Course {

    private final String courseName;
    private final int creditHours;
    private final List<Assignment> assignments;

    public Course(String courseName, int creditHours) {
        if (creditHours <= 0) {
            throw new IllegalArgumentException("Credit hours must be > 0");
        }
        this.courseName  = courseName;
        this.creditHours = creditHours;
        this.assignments = new ArrayList<>();
    }

    public void addAssignment(Assignment assignment) {
        assignments.add(assignment);
    }

    /**
     * Average score (0–100) for all assignments in the given category.
     * Returns -1.0 if the category has no assignments (excluded from grade).
     */
    public double getCategoryAverage(GradeCategory category) {
        List<Assignment> inCategory = assignments.stream()
                .filter(a -> a.getCategory() == category)
                .collect(Collectors.toList());

        if (inCategory.isEmpty()) {
            return -1.0;  // sentinel: category excluded
        }

        double sum = inCategory.stream()
                .mapToDouble(Assignment::getScorePercentage)
                .sum();
        return sum / inCategory.size();
    }

    /**
     * Final course grade as a percentage (0–100).
     * Uses re-normalized weights when some categories have no assignments.
     */
    public double getCourseGradePercentage() {
        double totalWeight   = 0.0;
        double weightedScore = 0.0;

        for (GradeCategory cat : GradeCategory.values()) {
            double avg = getCategoryAverage(cat);
            if (avg >= 0) {
                totalWeight   += cat.getWeight();
                weightedScore += avg * cat.getWeight();
            }
        }

        if (totalWeight == 0) {
            return 0.0;  // no assignments at all
        }

        // Re-normalize: divide by the actual total weight used, not 100
        return weightedScore / totalWeight;
    }

    public LetterGrade getLetterGrade() {
        return LetterGrade.fromPercentage(getCourseGradePercentage());
    }

    // --- Getters ---

    public String getCourseName()            { return courseName; }
    public int getCreditHours()              { return creditHours; }
    public List<Assignment> getAssignments() { return Collections.unmodifiableList(assignments); }

    @Override
    public String toString() {
        return String.format("%s (%d cr) — %.2f%% %s",
                courseName, creditHours,
                getCourseGradePercentage(), getLetterGrade());
    }
}
