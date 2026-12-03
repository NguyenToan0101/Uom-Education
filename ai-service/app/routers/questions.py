"""POST /questions/suggest – gợi ý câu hỏi từ một bài học (phân hệ Bài tập về nhà, Toán thích ứng)."""
from __future__ import annotations

from dataclasses import asdict
from typing import Any, Literal

from fastapi import APIRouter, Depends
from pydantic import BaseModel, Field

from app.deps import generation, require_service_token
from app.generation import GenerationService
from app.prompts import registry
from app.qa.question_checks import check_batch

router = APIRouter(prefix="/questions", tags=["questions"], dependencies=[Depends(require_service_token)])

QuestionTypeName = Literal["SINGLE_CHOICE", "MULTIPLE_CHOICE", "TRUE_FALSE", "FILL_BLANK", "MATCHING", "ORDERING",
                           "SHORT_ANSWER"]


class SkillIn(BaseModel):
    code: str = Field(max_length=40)
    description: str = Field(max_length=1000)


class SuggestRequest(BaseModel):
    #: Mã trường – chỉ dùng tính ngân sách, KHÔNG đưa vào prompt.
    school_id: str = Field(max_length=64)
    subject_code: str = Field(max_length=32)
    subject_name: str = Field(max_length=100)
    grade_level: int = Field(ge=1, le=5)
    book_series: str | None = Field(default=None, max_length=100)
    topic_title: str = Field(max_length=300)
    lesson_title: str = Field(max_length=300)
    skills: list[SkillIn] = Field(min_length=1, max_length=20)
    question_types: list[QuestionTypeName] = Field(min_length=1)
    count: int = Field(default=5, ge=1, le=20)
    levels: list[Literal["M1", "M2", "M3"]] | None = None
    context_text: str | None = Field(default=None, max_length=6000)
    #: Đề các câu đã có trong ngân hàng cho bài này – để tránh trùng.
    avoid_stems: list[str] = Field(default_factory=list, max_length=50)
    #: Tăng lên khi giáo viên bấm "Gợi ý khác" (đổi khóa cache).
    variation: int = Field(default=0, ge=0, le=1000)


class WarningOut(BaseModel):
    code: str
    message: str


class SuggestedQuestion(BaseModel):
    type: str
    level: str
    skill_code: str
    #: Đúng định dạng QuestionBody của backend – lưu thẳng vào ngân hàng sau khi giáo viên duyệt.
    body: dict[str, Any]
    explanation: str
    warnings: list[WarningOut]
    verification: dict[str, Any] | None


class SuggestResponse(BaseModel):
    questions: list[SuggestedQuestion]
    template: str
    model: str
    cached: bool


@router.post("/suggest", response_model=SuggestResponse)
async def suggest(req: SuggestRequest, gen: GenerationService = Depends(generation)) -> SuggestResponse:
    template = registry.load("question_suggest")
    variables = req.model_dump(exclude={"school_id", "variation", "subject_code"})
    variables["skills"] = [s.model_dump() for s in req.skills]
    outcome = await gen.run(template, variables, school_id=req.school_id, task="questions.suggest",
                            cache_salt=f"variation={req.variation}")
    checked = check_batch(outcome.data["questions"], grade=req.grade_level, subject_code=req.subject_code,
                          allowed_skill_codes={s.code for s in req.skills}, existing_stems=req.avoid_stems)
    return SuggestResponse(
        questions=[SuggestedQuestion(**{**asdict(c), "warnings": [asdict(w) for w in c.warnings]}) for c in checked],
        template=outcome.template_ref, model=outcome.model, cached=outcome.cached)
