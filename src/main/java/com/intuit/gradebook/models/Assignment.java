package com.intuit.gradebook.models;

import com.intuit.gradebook.enums.GradeCategory;

/**
 * A single graded assignment within a course category.
 * Score is always expressed as pointsEarned / pointsPossible.
 */
public class Assignment {

    private final String name;
    private final double pointsEarned;
    private final double pointsPossible;
    private final GradeCategory category;

    public Assignment(String name, double pointsEarned, double pointsPossible, GradeCategory category) {
        if (pointsPossible <= 0) {
            throw new IllegalArgumentException("pointsPossible must be > 0 for assignment: " + name);
        }
        if (pointsEarned < 0) {
            throw new IllegalArgumentException("pointsEarned cannot be negative for assignment: " + name);
        }
        this.name           = name;
        this.pointsEarned   = pointsEarned;
        this.pointsPossible = pointsPossible;
        this.category       = category;
    }

    /** Returns score as a percentage (0–100). */
    public double getScorePercentage() {
        return (pointsEarned / pointsPossible) * 100.0;
    }

    public String getName()            { return name; }
    public double getPointsEarned()    { return pointsEarned; }
    public double getPointsPossible()  { return pointsPossible; }
    public GradeCategory getCategory() { return category; }

    @Override
    public String toString() {
        return String.format("%s [%s] %.1f/%.1f (%.1f%%)",
                name, category, pointsEarned, pointsPossible, getScorePercentage());
    }
}
