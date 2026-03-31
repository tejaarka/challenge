package com.intuit.gradebook.service;

import com.intuit.gradebook.enums.GradeCategory;
import com.intuit.gradebook.enums.LetterGrade;
import com.intuit.gradebook.interfaces.GradeBookOperations;
import com.intuit.gradebook.models.Assignment;
import com.intuit.gradebook.models.Course;
import com.intuit.gradebook.models.Student;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GradeBook service that manages students, course enrollment, assignments,
 * and all grade calculations.
 *
 * Grade calculation rules:
 *   1. Category average = mean of (pointsEarned / pointsPossible * 100) for that category.
 *   2. Categories with no assignments are excluded from the final grade calculation.
 *   3. Remaining category weights are re-normalized to 100% (handled in Course model).
 *   4. Missing/expected assignments are not tracked by slot; the average is over added assignments only.
 *   5. GPA is weighted by credit hours: Σ(gpaPoints × creditHours) / Σ(creditHours).
 */
public class GradeBook implements GradeBookOperations {

    /** studentId -> Student */
    private final Map<String, Student> students = new LinkedHashMap<>();

    // -------------------------------------------------------------------------
    // Student management
    // -------------------------------------------------------------------------

    @Override
    public void addStudent(String studentId, String name) {
        if (students.containsKey(studentId)) {
            throw new IllegalArgumentException("Student ID already exists: " + studentId);
        }
        students.put(studentId, new Student(studentId, name));
        System.out.printf("Added student: %s (%s)%n", name, studentId);
    }

    // -------------------------------------------------------------------------
    // Course enrollment
    // -------------------------------------------------------------------------

    @Override
    public void enrollInCourse(String studentId, String courseName, int creditHours) {
        Student student = getStudent(studentId);
        Course course = new Course(courseName, creditHours);
        student.enrollInCourse(course);
        System.out.printf("Enrolled %s in %s (%d credit hours)%n",
                student.getName(), courseName, creditHours);
    }

    // -------------------------------------------------------------------------
    // Assignment management
    // -------------------------------------------------------------------------

    @Override
    public void addAssignment(String studentId, String courseName, Assignment assignment) {
        Course course = getStudent(studentId).getCourse(courseName);
        course.addAssignment(assignment);
        System.out.printf("  Added assignment '%s' [%s] to %s for %s: %.1f/%.1f (%.1f%%)%n",
                assignment.getName(),
                assignment.getCategory(),
                courseName,
                getStudent(studentId).getName(),
                assignment.getPointsEarned(),
                assignment.getPointsPossible(),
                assignment.getScorePercentage());
    }

    // -------------------------------------------------------------------------
    // Grade calculations
    // -------------------------------------------------------------------------

    @Override
    public double getCategoryAverage(String studentId, String courseName, GradeCategory category) {
        return getStudent(studentId).getCourse(courseName).getCategoryAverage(category);
    }

    @Override
    public double getCourseGrade(String studentId, String courseName) {
        return getStudent(studentId).getCourse(courseName).getCourseGradePercentage();
    }

    @Override
    public LetterGrade getCourseLetterGrade(String studentId, String courseName) {
        return getStudent(studentId).getCourse(courseName).getLetterGrade();
    }

    @Override
    public double calculateGPA(String studentId) {
        Student student = getStudent(studentId);
        if (student.getCourses().isEmpty()) {
            return 0.0;
        }

        double totalWeightedPoints = 0.0;
        double totalCreditHours    = 0.0;

        for (Course course : student.getCourses().values()) {
            double gpaPoints = course.getLetterGrade().getGpaPoints();
            totalWeightedPoints += gpaPoints * course.getCreditHours();
            totalCreditHours    += course.getCreditHours();
        }

        return totalWeightedPoints / totalCreditHours;
    }

    // -------------------------------------------------------------------------
    // Transcript
    // -------------------------------------------------------------------------

    @Override
    public void generateTranscript(String studentId) {
        Student student = getStudent(studentId);

        System.out.println("\n" + "=".repeat(68));
        System.out.printf("  ACADEMIC TRANSCRIPT%n");
        System.out.printf("  Student : %s%n", student.getName());
        System.out.printf("  ID      : %s%n", student.getStudentId());
        System.out.println("=".repeat(68));

        if (student.getCourses().isEmpty()) {
            System.out.println("  No courses enrolled.");
            System.out.println("=".repeat(68) + "\n");
            return;
        }

        for (Course course : student.getCourses().values()) {
            System.out.printf("%n  Course  : %-30s  Credits: %d%n",
                    course.getCourseName(), course.getCreditHours());
            System.out.println("  " + "-".repeat(64));

            // Print category breakdown
            System.out.printf("  %-15s %8s  %8s%n", "Category", "Weight", "Average");
            System.out.println("  " + "-".repeat(36));

            for (GradeCategory cat : GradeCategory.values()) {
                double avg = course.getCategoryAverage(cat);
                if (avg < 0) {
                    System.out.printf("  %-15s %7.0f%%  %8s%n", cat, cat.getWeight(), "N/A");
                } else {
                    System.out.printf("  %-15s %7.0f%%  %7.2f%%%n", cat, cat.getWeight(), avg);
                }
            }

            System.out.println("  " + "-".repeat(36));
            double pct = course.getCourseGradePercentage();
            LetterGrade letter = course.getLetterGrade();
            System.out.printf("  Final Grade     : %.2f%%  (%s)%n", pct, letter);
            System.out.printf("  GPA Points      : %.1f%n", letter.getGpaPoints());

            // List individual assignments
            if (!course.getAssignments().isEmpty()) {
                System.out.println("\n  Assignments:");
                for (Assignment a : course.getAssignments()) {
                    System.out.printf("    %-30s [%-10s] %5.1f / %5.1f  (%5.1f%%)%n",
                            a.getName(), a.getCategory(),
                            a.getPointsEarned(), a.getPointsPossible(),
                            a.getScorePercentage());
                }
            }
        }

        System.out.println("\n" + "=".repeat(68));
        System.out.printf("  Cumulative GPA  : %.2f / 4.00%n", calculateGPA(studentId));
        System.out.println("=".repeat(68) + "\n");
    }

    // -------------------------------------------------------------------------
    // Lookup
    // -------------------------------------------------------------------------

    @Override
    public Student getStudent(String studentId) {
        Student student = students.get(studentId);
        if (student == null) {
            throw new IllegalArgumentException("Student not found: " + studentId);
        }
        return student;
    }

    public Map<String, Student> getAllStudents() {
        return java.util.Collections.unmodifiableMap(students);
    }
}
