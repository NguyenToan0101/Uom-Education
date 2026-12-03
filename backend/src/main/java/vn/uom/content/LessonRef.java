package vn.uom.content;

import java.util.UUID;

public record LessonRef(UUID id, String title, UUID topicId, String topicTitle, UUID textbookId,
                        String subjectCode, String bookSeriesCode, int gradeLevel) {}
