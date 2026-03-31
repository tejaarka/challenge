package com.intuit.gradebook.enums;

/**
 * Fixed grading categories with their percentage weights.
 * Weights must total 100% when all categories are present.
 */
public enum GradeCategory {
    HOMEWORK(20.0),
    QUIZZES(20.0),
    MIDTERM(25.0),
    FINAL_EXAM(35.0);

    private final double weight;

    GradeCategory(double weight) {
        this.weight = weight;
    }

    public double getWeight() {
        return weight;
    }
}
