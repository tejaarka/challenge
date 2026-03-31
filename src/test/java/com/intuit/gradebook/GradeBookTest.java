package com.intuit.gradebook;

import com.intuit.gradebook.enums.GradeCategory;
import com.intuit.gradebook.enums.LetterGrade;
import com.intuit.gradebook.models.Assignment;
import com.intuit.gradebook.models.Course;
import com.intuit.gradebook.models.Student;
import com.intuit.gradebook.service.GradeBook;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Student GradeBook System Tests")
class GradeBookTest {

    private GradeBook gradeBook;

    @BeforeEach
    void setUp() {
        gradeBook = new GradeBook();
    }

    // =========================================================================
    // addStudent
    // =========================================================================

    @Test
    @DisplayName("addStudent registers a new student successfully")
    void addStudent_valid_succeeds() {
        gradeBook.addStudent("S001", "Alice");
        Student student = gradeBook.getStudent("S001");
        assertEquals("Alice", student.getName());
        assertEquals("S001", student.getStudentId());
    }

    @Test
    @DisplayName("addStudent throws when duplicate studentId is used")
    void addStudent_duplicateId_throwsException() {
        gradeBook.addStudent("S001", "Alice");
        assertThrows(IllegalArgumentException.class,
                () -> gradeBook.addStudent("S001", "Bob"));
    }

    @Test
    @DisplayName("getStudent throws for unknown studentId")
    void getStudent_unknownId_throwsException() {
        assertThrows(IllegalArgumentException.class,
                () -> gradeBook.getStudent("X999"));
    }

    // =========================================================================
    // enrollInCourse
    // =========================================================================

    @Test
    @DisplayName("enrollInCourse creates course under the student")
    void enrollInCourse_valid_courseExists() {
        gradeBook.addStudent("S001", "Alice");
        gradeBook.enrollInCourse("S001", "CS101", 3);
        assertTrue(gradeBook.getStudent("S001").isEnrolledIn("CS101"));
    }

    @Test
    @DisplayName("enrollInCourse throws when student already enrolled in same course")
    void enrollInCourse_duplicate_throwsException() {
        gradeBook.addStudent("S001", "Alice");
        gradeBook.enrollInCourse("S001", "CS101", 3);
        assertThrows(IllegalArgumentException.class,
                () -> gradeBook.enrollInCourse("S001", "CS101", 3));
    }

    @Test
    @DisplayName("enrollInCourse throws when student not found")
    void enrollInCourse_unknownStudent_throwsException() {
        assertThrows(IllegalArgumentException.class,
                () -> gradeBook.enrollInCourse("X999", "CS101", 3));
    }

    // =========================================================================
    // addAssignment
    // =========================================================================

    @Test
    @DisplayName("addAssignment adds to correct course")
    void addAssignment_valid_appearsInCourse() {
        gradeBook.addStudent("S001", "Alice");
        gradeBook.enrollInCourse("S001", "CS101", 3);
        gradeBook.addAssignment("S001", "CS101",
                new Assignment("HW1", 80, 100, GradeCategory.HOMEWORK));
        assertEquals(1, gradeBook.getStudent("S001").getCourse("CS101").getAssignments().size());
    }

    @Test
    @DisplayName("Assignment pointsPossible <= 0 throws IllegalArgumentException")
    void addAssignment_zeroPossible_throwsException() {
        assertThrows(IllegalArgumentException.class,
                () -> new Assignment("Bad", 0, 0, GradeCategory.HOMEWORK));
    }

    @Test
    @DisplayName("Assignment negative pointsEarned throws IllegalArgumentException")
    void addAssignment_negativeEarned_throwsException() {
        assertThrows(IllegalArgumentException.class,
                () -> new Assignment("Bad", -5, 100, GradeCategory.HOMEWORK));
    }

    // =========================================================================
    // getCategoryAverage
    // =========================================================================

    @Test
    @DisplayName("getCategoryAverage returns correct mean for multiple assignments")
    void getCategoryAverage_multipleAssignments_correctMean() {
        gradeBook.addStudent("S001", "Alice");
        gradeBook.enrollInCourse("S001", "CS101", 3);
        gradeBook.addAssignment("S001", "CS101", new Assignment("HW1", 80, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "CS101", new Assignment("HW2", 60, 100, GradeCategory.HOMEWORK));
        // avg = (80 + 60) / 2 = 70
        assertEquals(70.0, gradeBook.getCategoryAverage("S001", "CS101", GradeCategory.HOMEWORK), 0.001);
    }

    @Test
    @DisplayName("getCategoryAverage returns -1.0 for category with no assignments")
    void getCategoryAverage_emptyCategory_returnsNegativeOne() {
        gradeBook.addStudent("S001", "Alice");
        gradeBook.enrollInCourse("S001", "CS101", 3);
        assertEquals(-1.0,
                gradeBook.getCategoryAverage("S001", "CS101", GradeCategory.FINAL_EXAM), 0.001);
    }

    @Test
    @DisplayName("getCategoryAverage handles perfect score correctly")
    void getCategoryAverage_perfectScore_returns100() {
        gradeBook.addStudent("S001", "Alice");
        gradeBook.enrollInCourse("S001", "CS101", 3);
        gradeBook.addAssignment("S001", "CS101", new Assignment("Q1", 20, 20, GradeCategory.QUIZZES));
        assertEquals(100.0,
                gradeBook.getCategoryAverage("S001", "CS101", GradeCategory.QUIZZES), 0.001);
    }

    // =========================================================================
    // getCourseGrade — weighted calculation
    // =========================================================================

    @Test
    @DisplayName("getCourseGrade returns correct weighted average when all categories present")
    void getCourseGrade_allCategories_correctWeightedAvg() {
        gradeBook.addStudent("S001", "Alice");
        gradeBook.enrollInCourse("S001", "CS101", 3);
        // Each category gets 100% → final should be 100%
        gradeBook.addAssignment("S001", "CS101", new Assignment("HW1",  100, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "CS101", new Assignment("Q1",    20,  20, GradeCategory.QUIZZES));
        gradeBook.addAssignment("S001", "CS101", new Assignment("Mid",  100, 100, GradeCategory.MIDTERM));
        gradeBook.addAssignment("S001", "CS101", new Assignment("Final",100, 100, GradeCategory.FINAL_EXAM));
        assertEquals(100.0, gradeBook.getCourseGrade("S001", "CS101"), 0.001);
    }

    @Test
    @DisplayName("getCourseGrade re-normalizes when one category is missing")
    void getCourseGrade_missingFinalExam_weightsReNormalized() {
        // Only HOMEWORK(20) + QUIZZES(20) + MIDTERM(25) present = 65% total weight
        // Each scores 80% → re-normalized grade should still be 80%
        gradeBook.addStudent("S001", "Alice");
        gradeBook.enrollInCourse("S001", "CS101", 3);
        gradeBook.addAssignment("S001", "CS101", new Assignment("HW1", 80, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "CS101", new Assignment("Q1",  16,  20, GradeCategory.QUIZZES));
        gradeBook.addAssignment("S001", "CS101", new Assignment("Mid", 80, 100, GradeCategory.MIDTERM));
        // No FINAL_EXAM
        assertEquals(80.0, gradeBook.getCourseGrade("S001", "CS101"), 0.001);
    }

    @Test
    @DisplayName("getCourseGrade returns 0.0 when no assignments added to any category")
    void getCourseGrade_noAssignments_returnsZero() {
        gradeBook.addStudent("S001", "Alice");
        gradeBook.enrollInCourse("S001", "CS101", 3);
        assertEquals(0.0, gradeBook.getCourseGrade("S001", "CS101"), 0.001);
    }

    @Test
    @DisplayName("getCourseGrade applies correct weights: FINAL_EXAM worth 35%")
    void getCourseGrade_finalExamWeight_appliedCorrectly() {
        // HOMEWORK=100%, QUIZZES=100%, MIDTERM=100%, FINAL_EXAM=0%
        // weighted: 20×1 + 20×1 + 25×1 + 35×0 = 65 / 100 = 65%
        gradeBook.addStudent("S001", "Alice");
        gradeBook.enrollInCourse("S001", "CS101", 3);
        gradeBook.addAssignment("S001", "CS101", new Assignment("HW",   100, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "CS101", new Assignment("Q1",    20,  20, GradeCategory.QUIZZES));
        gradeBook.addAssignment("S001", "CS101", new Assignment("Mid",  100, 100, GradeCategory.MIDTERM));
        gradeBook.addAssignment("S001", "CS101", new Assignment("Fin",    0, 100, GradeCategory.FINAL_EXAM));
        assertEquals(65.0, gradeBook.getCourseGrade("S001", "CS101"), 0.001);
    }

    // =========================================================================
    // Letter grade boundary tests
    // =========================================================================

    @Test
    @DisplayName("Letter grade A assigned for score >= 90")
    void letterGrade_90_returnsA() {
        assertEquals(LetterGrade.A, LetterGrade.fromPercentage(90.0));
        assertEquals(LetterGrade.A, LetterGrade.fromPercentage(100.0));
        assertEquals(LetterGrade.A, LetterGrade.fromPercentage(95.5));
    }

    @Test
    @DisplayName("Letter grade B assigned for score 80–89.99")
    void letterGrade_80to89_returnsB() {
        assertEquals(LetterGrade.B, LetterGrade.fromPercentage(80.0));
        assertEquals(LetterGrade.B, LetterGrade.fromPercentage(89.99));
    }

    @Test
    @DisplayName("Letter grade C assigned for score 70–79.99")
    void letterGrade_70to79_returnsC() {
        assertEquals(LetterGrade.C, LetterGrade.fromPercentage(70.0));
        assertEquals(LetterGrade.C, LetterGrade.fromPercentage(79.99));
    }

    @Test
    @DisplayName("Letter grade D assigned for score 60–69.99")
    void letterGrade_60to69_returnsD() {
        assertEquals(LetterGrade.D, LetterGrade.fromPercentage(60.0));
        assertEquals(LetterGrade.D, LetterGrade.fromPercentage(69.99));
    }

    @Test
    @DisplayName("Letter grade F assigned for score below 60")
    void letterGrade_below60_returnsF() {
        assertEquals(LetterGrade.F, LetterGrade.fromPercentage(59.99));
        assertEquals(LetterGrade.F, LetterGrade.fromPercentage(0.0));
    }

    // =========================================================================
    // GPA calculation
    // =========================================================================

    @Test
    @DisplayName("calculateGPA returns 0.0 for student with no courses")
    void calculateGPA_noCourses_returnsZero() {
        gradeBook.addStudent("S001", "Alice");
        assertEquals(0.0, gradeBook.calculateGPA("S001"), 0.001);
    }

    @Test
    @DisplayName("calculateGPA returns 4.0 for all-A student")
    void calculateGPA_allAs_returns4() {
        gradeBook.addStudent("S001", "Alice");
        gradeBook.enrollInCourse("S001", "CS101", 3);
        gradeBook.addAssignment("S001", "CS101", new Assignment("A", 100, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "CS101", new Assignment("B", 100, 100, GradeCategory.QUIZZES));
        gradeBook.addAssignment("S001", "CS101", new Assignment("C", 100, 100, GradeCategory.MIDTERM));
        gradeBook.addAssignment("S001", "CS101", new Assignment("D", 100, 100, GradeCategory.FINAL_EXAM));
        assertEquals(4.0, gradeBook.calculateGPA("S001"), 0.001);
    }

    @Test
    @DisplayName("calculateGPA is weighted by credit hours")
    void calculateGPA_weightedByCreditHours() {
        // Course1 (3cr) = A (4.0), Course2 (1cr) = F (0.0)
        // GPA = (4.0×3 + 0.0×1) / (3+1) = 12/4 = 3.0
        gradeBook.addStudent("S001", "Alice");
        gradeBook.enrollInCourse("S001", "CS101", 3);
        gradeBook.enrollInCourse("S001", "GYM101", 1);

        // CS101 → A (100%)
        gradeBook.addAssignment("S001", "CS101", new Assignment("HW",  100, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "CS101", new Assignment("Q",    20,  20, GradeCategory.QUIZZES));
        gradeBook.addAssignment("S001", "CS101", new Assignment("Mid", 100, 100, GradeCategory.MIDTERM));
        gradeBook.addAssignment("S001", "CS101", new Assignment("Fin", 100, 100, GradeCategory.FINAL_EXAM));

        // GYM101 → F (0%)
        gradeBook.addAssignment("S001", "GYM101", new Assignment("HW",  0, 100, GradeCategory.HOMEWORK));
        gradeBook.addAssignment("S001", "GYM101", new Assignment("Q",   0,  20, GradeCategory.QUIZZES));
        gradeBook.addAssignment("S001", "GYM101", new Assignment("Mid", 0, 100, GradeCategory.MIDTERM));
        gradeBook.addAssignment("S001", "GYM101", new Assignment("Fin", 0, 100, GradeCategory.FINAL_EXAM));

        assertEquals(3.0, gradeBook.calculateGPA("S001"), 0.001);
    }

    @Test
    @DisplayName("calculateGPA throws for unknown student")
    void calculateGPA_unknownStudent_throwsException() {
        assertThrows(IllegalArgumentException.class,
                () -> gradeBook.calculateGPA("X999"));
    }

    // =========================================================================
    // GPA point mapping
    // =========================================================================

    @Test
    @DisplayName("GradeCategory weights sum to 100")
    void gradeCategory_weightsSumTo100() {
        double total = 0;
        for (GradeCategory cat : GradeCategory.values()) {
            total += cat.getWeight();
        }
        assertEquals(100.0, total, 0.001);
    }

    @Test
    @DisplayName("LetterGrade GPA points are correct for all grades")
    void letterGrade_gpaPointsCorrect() {
        assertEquals(4.0, LetterGrade.A.getGpaPoints(), 0.001);
        assertEquals(3.0, LetterGrade.B.getGpaPoints(), 0.001);
        assertEquals(2.0, LetterGrade.C.getGpaPoints(), 0.001);
        assertEquals(1.0, LetterGrade.D.getGpaPoints(), 0.001);
        assertEquals(0.0, LetterGrade.F.getGpaPoints(), 0.001);
    }

    // =========================================================================
    // Course model — re-normalization edge cases
    // =========================================================================

    @Test
    @DisplayName("Course with only one category present uses 100% of that category weight")
    void courseGrade_oneCategoryOnly_equals100PercentOfThatScore() {
        Course course = new Course("Solo", 3);
        course.addAssignment(new Assignment("Q1", 75, 100, GradeCategory.FINAL_EXAM));
        // Only FINAL_EXAM(35%) is present → re-normalized to 100% → grade = 75%
        assertEquals(75.0, course.getCourseGradePercentage(), 0.001);
    }

    @Test
    @DisplayName("Course score percentage is zero when no assignments added")
    void courseGrade_noAssignments_returnsZero() {
        Course course = new Course("Empty", 3);
        assertEquals(0.0, course.getCourseGradePercentage(), 0.001);
    }

    // =========================================================================
    // generateTranscript — smoke test (no exception)
    // =========================================================================

    @Test
    @DisplayName("generateTranscript runs without exception for enrolled student")
    void generateTranscript_enrolled_noException() {
        gradeBook.addStudent("S001", "Alice");
        gradeBook.enrollInCourse("S001", "CS101", 3);
        gradeBook.addAssignment("S001", "CS101",
                new Assignment("HW1", 90, 100, GradeCategory.HOMEWORK));
        assertDoesNotThrow(() -> gradeBook.generateTranscript("S001"));
    }

    @Test
    @DisplayName("generateTranscript runs without exception for student with no courses")
    void generateTranscript_noCourses_noException() {
        gradeBook.addStudent("S001", "Alice");
        assertDoesNotThrow(() -> gradeBook.generateTranscript("S001"));
    }
}
