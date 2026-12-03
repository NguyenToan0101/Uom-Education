package vn.uom.questionbank;

public enum QuestionType {
    SINGLE_CHOICE, MULTIPLE_CHOICE, TRUE_FALSE, MATCHING, ORDERING, FILL_BLANK, SHORT_ANSWER, ESSAY;

    public boolean isAutoGradable() {
        return this != SHORT_ANSWER && this != ESSAY;
    }
}
