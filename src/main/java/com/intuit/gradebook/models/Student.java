package com.intuit.gradebook.models;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A student with an ordered map of enrolled courses (courseName -> Course).
 */
public class Student {

    private final String studentId;
    private final String name;
    private final Map<String, Course> courses;  // key = courseName

    public Student(String studentId, String name) {
        this.studentId = studentId;
        this.name      = name;
        this.courses   = new LinkedHashMap<>();
    }

    /**
     * Enroll the student in a new course.
     *
     * @throws IllegalArgumentException if already enrolled in a course with the same name
     */
    public void enrollInCourse(Course course) {
        if (courses.containsKey(course.getCourseName())) {
            throw new IllegalArgumentException(
                    name + " is already enrolled in " + course.getCourseName());
        }
        courses.put(course.getCourseName(), course);
    }

    /**
     * Retrieves an enrolled course by name.
     *
     * @throws IllegalArgumentException if not found
     */
    public Course getCourse(String courseName) {
        Course course = courses.get(courseName);
        if (course == null) {
            throw new IllegalArgumentException(
                    name + " is not enrolled in course: " + courseName);
        }
        return course;
    }

    public boolean isEnrolledIn(String courseName) {
        return courses.containsKey(courseName);
    }

    public String getStudentId()                  { return studentId; }
    public String getName()                        { return name; }
    public Map<String, Course> getCourses()        { return Collections.unmodifiableMap(courses); }

    @Override
    public String toString() {
        return String.format("Student[%s | %s | courses=%d]", studentId, name, courses.size());
    }
}
