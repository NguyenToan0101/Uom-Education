package vn.uom.questionbank;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Câu trả lời của học sinh. {@code type} trùng tên loại câu hỏi. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = Answer.SingleChoiceAnswer.class, name = "SINGLE_CHOICE"),
        @JsonSubTypes.Type(value = Answer.MultipleChoiceAnswer.class, name = "MULTIPLE_CHOICE"),
        @JsonSubTypes.Type(value = Answer.TrueFalseAnswer.class, name = "TRUE_FALSE"),
        @JsonSubTypes.Type(value = Answer.MatchingAnswer.class, name = "MATCHING"),
        @JsonSubTypes.Type(value = Answer.OrderingAnswer.class, name = "ORDERING"),
        @JsonSubTypes.Type(value = Answer.FillBlankAnswer.class, name = "FILL_BLANK"),
        @JsonSubTypes.Type(value = Answer.TextAnswer.class, names = {"SHORT_ANSWER", "ESSAY"}),
})
public sealed interface Answer {
    record SingleChoiceAnswer(String optionId) implements Answer {}

    record MultipleChoiceAnswer(Set<String> optionIds) implements Answer {}

    record TrueFalseAnswer(Map<String, Boolean> values) implements Answer {}

    record MatchingAnswer(Map<String, String> pairs) implements Answer {}

    record OrderingAnswer(List<String> order) implements Answer {}

    record FillBlankAnswer(Map<String, String> values) implements Answer {}

    record TextAnswer(String text) implements Answer {}
}
