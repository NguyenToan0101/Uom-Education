package vn.uom.content.internal;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import vn.uom.shared.persistence.AssignedIdEntity;

import java.util.UUID;

@Entity
@Table(name = "subject")
class Subject {
    @Id String code;
    String name;
    int sortOrder;

    protected Subject() {}
}

@Entity
@Table(name = "book_series")
class BookSeries {
    @Id String code;
    String name;

    protected BookSeries() {}
}

@Entity
@Table(name = "textbook")
class Textbook extends AssignedIdEntity {
    String subjectCode;
    String bookSeriesCode;
    int gradeLevel;
    int volume;
    String title;

    protected Textbook() {}

    Textbook(String subjectCode, String bookSeriesCode, int gradeLevel, int volume, String title) {
        this.subjectCode = subjectCode;
        this.bookSeriesCode = bookSeriesCode;
        this.gradeLevel = gradeLevel;
        this.volume = volume;
        this.title = title;
    }
}

@Entity
@Table(name = "topic")
class Topic extends AssignedIdEntity {
    UUID textbookId;
    String title;
    int sortOrder;

    protected Topic() {}

    Topic(UUID textbookId, String title, int sortOrder) {
        this.textbookId = textbookId;
        this.title = title;
        this.sortOrder = sortOrder;
    }
}

@Entity
@Table(name = "lesson")
class Lesson extends AssignedIdEntity {
    UUID topicId;
    String title;
    int sortOrder;
    Integer weekNo;

    protected Lesson() {}

    Lesson(UUID topicId, String title, int sortOrder, Integer weekNo) {
        this.topicId = topicId;
        this.title = title;
        this.sortOrder = sortOrder;
        this.weekNo = weekNo;
    }
}

@Entity
@Table(name = "skill")
class Skill extends AssignedIdEntity {
    String code;
    String subjectCode;
    int gradeLevel;
    String strand;
    String description;

    protected Skill() {}

    Skill(String code, String subjectCode, int gradeLevel, String strand, String description) {
        this.code = code;
        this.subjectCode = subjectCode;
        this.gradeLevel = gradeLevel;
        this.strand = strand;
        this.description = description;
    }
}
