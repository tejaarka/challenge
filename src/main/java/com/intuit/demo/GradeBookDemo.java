package com.intuit.demo;

import com.intuit.gradebook.enums.GradeCategory;
import com.intuit.gradebook.models.Assignment;
import com.intuit.gradebook.service.GradeBook;

/**
 * Demonstrates Assignment 2: Student GradeBook System
 *
 * Scenario — 3 students, varied courses:
 *
 *   Alice Chen     : CS101 (3cr), MATH201 (4cr), ENG101 (3cr)
 *   Bob Martinez   : CS101 (3cr), PHYS101 (4cr)
 *   Carol Williams : MATH201 (4cr), ENG101 (3cr), HIST101 (3cr)
 *
 * Edge cases demonstrated:
 *   - Missing category (no FINAL_EXAM in one course) — excluded + weights re-normalized
 *   - Low scores triggering D and F grades
 *   - All categories present for a perfect-score student
 *   - GPA weighted by credit hours
 */
public class GradeBookDemo {

    public static void main(String[] args) {
        GradeBook gradeBook = new GradeBook();

        // ---------------------------------------------------------------
        // Register students
        // ---------------------------------------------------------------
        printHeader("REGISTERING STUDENTS");

        gradeBook.addStudent("S001", "Alice Chen");
        gradeBook.addStudent("S002", "Bob Martinez");
        gradeBook.addStudent("S003", "Carol Williams");

        // ---------------------------------------------------------------
        // Enroll in courses
        // ---------------------------------------------------------------
        printHeader("ENROLLING IN COURSES");

        gradeBook.enrollInCourse("S001", "CS101 - Intro to Programming",    3);
        gradeBook.enrollInCourse("S001", "MATH201 - Calculus I",             4);
        gradeBook.enrollInCourse("S001", "ENG101 - English Composition",     3);

        gradeBook.enrollInCourse("S002", "CS101 - Intro to Programming",    3);
        gradeBook.enrollInCourse("S002", "PHYS101 - Physics I",              4);

        gradeBook.enrollInCourse("S003", "MATH201 - Calculus I",             4);
        gradeBook.enrollInCourse("S003", "ENG101 - English Composition",     3);
        gradeBook.enrollInCourse("S003", "HIST101 - World History",          3);

        // ---------------------------------------------------------------
        // STUDENT 1: Alice — strong overall, edge case: no FINAL_EXAM in ENG101
        // ---------------------------------------------------------------
        printHeader("ALICE — ADDING ASSIGNMENTS");

        // CS101 — all 4 categories present, excellent scores → A
        gradeBook.addAssignment("S001", "CS101 - Intro to Programming",
                new Assignment("HW1", 95, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "CS101 - Intro to Programming",
                new Assignment("HW2", 88, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "CS101 - Intro to Programming",
                new Assignment("HW3", 92, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "CS101 - Intro to Programming",
                new Assignment("Quiz1", 18, 20, GradeCategory.QUIZZES));
        gradeBook.addAssignment("S001", "CS101 - Intro to Programming",
                new Assignment("Quiz2", 17, 20, GradeCategory.QUIZZES));
        gradeBook.addAssignment("S001", "CS101 - Intro to Programming",
                new Assignment("Midterm Exam", 87, 100, GradeCategory.MIDTERM));
        gradeBook.addAssignment("S001", "CS101 - Intro to Programming",
                new Assignment("Final Exam",   91, 100, GradeCategory.FINAL_EXAM));

        // MATH201 — good scores → B
        gradeBook.addAssignment("S001", "MATH201 - Calculus I",
                new Assignment("HW1", 78, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "MATH201 - Calculus I",
                new Assignment("HW2", 82, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "MATH201 - Calculus I",
                new Assignment("Quiz1", 14, 20, GradeCategory.QUIZZES));
        gradeBook.addAssignment("S001", "MATH201 - Calculus I",
                new Assignment("Midterm Exam", 79, 100, GradeCategory.MIDTERM));
        gradeBook.addAssignment("S001", "MATH201 - Calculus I",
                new Assignment("Final Exam",   83, 100, GradeCategory.FINAL_EXAM));

        // ENG101 — EDGE CASE: no FINAL_EXAM submitted; weights re-normalized over 3 categories
        gradeBook.addAssignment("S001", "ENG101 - English Composition",
                new Assignment("Essay 1",  90, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "ENG101 - English Composition",
                new Assignment("Essay 2",  85, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "ENG101 - English Composition",
                new Assignment("Pop Quiz", 16, 20,  GradeCategory.QUIZZES));
        gradeBook.addAssignment("S001", "ENG101 - English Composition",
                new Assignment("Midterm",  88, 100, GradeCategory.MIDTERM));
        // NOTE: No FINAL_EXAM added — will be excluded from grade calculation

        // ---------------------------------------------------------------
        // STUDENT 2: Bob — mixed results, one failing course
        // ---------------------------------------------------------------
        printHeader("BOB — ADDING ASSIGNMENTS");

        // CS101 — average performance → C
        gradeBook.addAssignment("S002", "CS101 - Intro to Programming",
                new Assignment("HW1", 70, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S002", "CS101 - Intro to Programming",
                new Assignment("HW2", 65, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S002", "CS101 - Intro to Programming",
                new Assignment("Quiz1", 13, 20, GradeCategory.QUIZZES));
        gradeBook.addAssignment("S002", "CS101 - Intro to Programming",
                new Assignment("Midterm Exam", 72, 100, GradeCategory.MIDTERM));
        gradeBook.addAssignment("S002", "CS101 - Intro to Programming",
                new Assignment("Final Exam",   68, 100, GradeCategory.FINAL_EXAM));

        // PHYS101 — poor performance → F
        gradeBook.addAssignment("S002", "PHYS101 - Physics I",
                new Assignment("HW1",  45, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S002", "PHYS101 - Physics I",
                new Assignment("HW2",  50, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S002", "PHYS101 - Physics I",
                new Assignment("Quiz1", 7, 20,  GradeCategory.QUIZZES));
        gradeBook.addAssignment("S002", "PHYS101 - Physics I",
                new Assignment("Midterm Exam", 42, 100, GradeCategory.MIDTERM));
        gradeBook.addAssignment("S002", "PHYS101 - Physics I",
                new Assignment("Final Exam",   55, 100, GradeCategory.FINAL_EXAM));

        // ---------------------------------------------------------------
        // STUDENT 3: Carol — varied, one D and one A
        // ---------------------------------------------------------------
        printHeader("CAROL — ADDING ASSIGNMENTS");

        // MATH201 — borderline D
        gradeBook.addAssignment("S003", "MATH201 - Calculus I",
                new Assignment("HW1",  62, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S003", "MATH201 - Calculus I",
                new Assignment("HW2",  58, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S003", "MATH201 - Calculus I",
                new Assignment("Quiz1", 10, 20, GradeCategory.QUIZZES));
        gradeBook.addAssignment("S003", "MATH201 - Calculus I",
                new Assignment("Midterm Exam", 63, 100, GradeCategory.MIDTERM));
        gradeBook.addAssignment("S003", "MATH201 - Calculus I",
                new Assignment("Final Exam",   65, 100, GradeCategory.FINAL_EXAM));

        // ENG101 — excellent → A
        gradeBook.addAssignment("S003", "ENG101 - English Composition",
                new Assignment("Essay 1",  96, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S003", "ENG101 - English Composition",
                new Assignment("Essay 2",  94, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S003", "ENG101 - English Composition",
                new Assignment("Pop Quiz", 19, 20,  GradeCategory.QUIZZES));
        gradeBook.addAssignment("S003", "ENG101 - English Composition",
                new Assignment("Midterm",  93, 100, GradeCategory.MIDTERM));
        gradeBook.addAssignment("S003", "ENG101 - English Composition",
                new Assignment("Final",    97, 100, GradeCategory.FINAL_EXAM));

        // HIST101 — EDGE CASE: only HOMEWORK and FINAL_EXAM present; others excluded + re-normalized
        gradeBook.addAssignment("S003", "HIST101 - World History",
                new Assignment("Reading Response 1", 80, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S003", "HIST101 - World History",
                new Assignment("Reading Response 2", 75, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S003", "HIST101 - World History",
                new Assignment("Final Essay", 84, 100, GradeCategory.FINAL_EXAM));
        // NOTE: No QUIZZES or MIDTERM — both excluded, remaining weights re-normalized

        // ---------------------------------------------------------------
        // Quick GPA summary before full transcripts
        // ---------------------------------------------------------------
        printHeader("QUICK GPA SUMMARY");

        System.out.printf("  Alice GPA   : %.2f%n", gradeBook.calculateGPA("S001"));
        System.out.printf("  Bob GPA     : %.2f%n", gradeBook.calculateGPA("S002"));
        System.out.printf("  Carol GPA   : %.2f%n", gradeBook.calculateGPA("S003"));

        // ---------------------------------------------------------------
        // Full transcripts
        // ---------------------------------------------------------------
        printHeader("GENERATING FULL TRANSCRIPTS");

        gradeBook.generateTranscript("S001");
        gradeBook.generateTranscript("S002");
        gradeBook.generateTranscript("S003");
    }

    private static void printHeader(String title) {
        System.out.println("\n" + "─".repeat(60));
        System.out.println("  " + title);
        System.out.println("─".repeat(60));
    }
}
