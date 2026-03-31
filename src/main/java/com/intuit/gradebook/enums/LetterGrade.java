package com.intuit.gradebook.enums;

/**
 * Letter grade thresholds and GPA point values.
 * fromPercentage() uses the highest matching threshold.
 */
public enum LetterGrade {
    A(90.0, 4.0),
    B(80.0, 3.0),
    C(70.0, 2.0),
    D(60.0, 1.0),
    F(0.0,  0.0);

    private final double minPercentage;
    private final double gpaPoints;

    LetterGrade(double minPercentage, double gpaPoints) {
        this.minPercentage = minPercentage;
        this.gpaPoints = gpaPoints;
    }

    public double getMinPercentage() {
        return minPercentage;
    }

    public double getGpaPoints() {
        return gpaPoints;
    }

    /**
     * Converts a numeric percentage to the appropriate letter grade.
     * Enum constants are evaluated top-to-bottom (highest threshold first).
     */
    public static LetterGrade fromPercentage(double percentage) {
        for (LetterGrade grade : values()) {
            if (percentage >= grade.minPercentage) {
                return grade;
            }
        }
        return F;
    }
}
