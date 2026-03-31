package com.intuit.gradebook.interfaces;

import com.intuit.gradebook.enums.GradeCategory;
import com.intuit.gradebook.enums.LetterGrade;
import com.intuit.gradebook.models.Assignment;
import com.intuit.gradebook.models.Student;

/**
 * Contract for all GradeBook service operations.
 */
public interface GradeBookOperations {

    /**
     * Registers a new student in the gradebook.
     *
     * @throws IllegalArgumentException if studentId already exists
     */
    void addStudent(String studentId, String name);

    /**
     * Enrolls a student in a course.
     *
     * @param creditHours must be > 0
     * @throws IllegalArgumentException if student not found or already enrolled
     */
    void enrollInCourse(String studentId, String courseName, int creditHours);

    /**
     * Adds an assignment to a student's course.
     *
     * @throws IllegalArgumentException if student or course not found
     */
    void addAssignment(String studentId, String courseName, Assignment assignment);

    /**
     * Returns the average score (0–100) for a category in a course.
     * Returns -1.0 if the category has no assignments (excluded).
     *
     * @throws IllegalArgumentException if student or course not found
     */
    double getCategoryAverage(String studentId, String courseName, GradeCategory category);

    /**
     * Returns the final course grade as a percentage (re-normalised over present categories).
     *
     * @throws IllegalArgumentException if student or course not found
     */
    double getCourseGrade(String studentId, String courseName);

    /**
     * Returns the letter grade for a course.
     *
     * @throws IllegalArgumentException if student or course not found
     */
    LetterGrade getCourseLetterGrade(String studentId, String courseName);

    /**
     * Calculates cumulative GPA weighted by course credit hours.
     *
     * Formula: Σ(gpaPoints × creditHours) / Σ(creditHours)
     * Returns 0.0 if student has no enrolled courses.
     *
     * @throws IllegalArgumentException if student not found
     */
    double calculateGPA(String studentId);

    /**
     * Prints a formatted academic transcript for the student to stdout.
     * Includes: all courses with category breakdowns, letter grades, credit hours, and cumulative GPA.
     *
     * @throws IllegalArgumentException if student not found
     */
    void generateTranscript(String studentId);

    /**
     * Retrieves a student by ID.
     *
     * @throws IllegalArgumentException if not found
     */
    Student getStudent(String studentId);
}
